package pe.gob.onpe.presentacionbackend.model.bd.service.impl;

import static pe.gob.onpe.presentacionbackend.utils.ConstantesComunes.ACTIVO_ARCHIVO;

import pe.gob.onpe.presentacionbackend.model.bd.documents.MaeCandidato;
import pe.gob.onpe.presentacionbackend.model.bd.documents.MaeEleccion;
import pe.gob.onpe.presentacionbackend.model.bd.documents.TabArchivo;
import pe.gob.onpe.presentacionbackend.model.bd.documents.VwPrActa;
import pe.gob.onpe.presentacionbackend.model.bd.documents.VwPrActaDetalle;
import pe.gob.onpe.presentacionbackend.model.bd.documents.VwPrActaLineaTiempo;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.ActaRepository;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.ActaRepositoryCustom;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeCandidatoRepository;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.TabArchivoRepository;
import pe.gob.onpe.presentacionbackend.model.bd.service.ActaService;
import pe.gob.onpe.presentacionbackend.model.dto.actas.*;
import pe.gob.onpe.presentacionbackend.utils.ConstantesComunes;
import pe.gob.onpe.presentacionbackend.utils.enums.TipoEleccionEnum;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
public class ActaServiceImpl implements ActaService {

	private static final String CACHE_ACTA_POR_ID = "acta_por_id_cache";
	private static final String CACHE_ACTAS = "actas_cache";
	private static final String CACHE_ACTAS_OBSERVADAS = "actas_observadas_cache";
	private static final String CACHE_ACTA_MESA = "acta_mesa_cache";

	private final ActaRepository actaRepository;
	private final ActaRepositoryCustom actaRepositoryCustom;
	private final MaeCandidatoRepository maeCandidatoRepository;
	private final TabArchivoRepository tabArchivoRepository;
	private final CacheManager cacheManager;
	private final RedissonClient redissonClient;

	public ActaServiceImpl(ActaRepository actaRepository, ActaRepositoryCustom actaRepositoryCustom,
						   MaeCandidatoRepository maeCandidatoRepository, TabArchivoRepository tabArchivoRepository,
						   CacheManager cacheManager,
						   RedissonClient redissonClient) {
		super();
		this.actaRepository = actaRepository;
		this.actaRepositoryCustom = actaRepositoryCustom;
		this.maeCandidatoRepository = maeCandidatoRepository;
		this.tabArchivoRepository = tabArchivoRepository;
		this.cacheManager = cacheManager;
		this.redissonClient = redissonClient;
	}

	@Override
	public void save(VwPrActa k) {
		this.actaRepository.save(k);
	}

	@Override
	public void saveAll(List<VwPrActa> k) {
		this.actaRepository.saveAll(k);
	}

	@Override
	public void deleteAll() {
		this.actaRepository.deleteAll();
	}

	@Override
	public List<VwPrActa> findAll() {
		return this.actaRepository.findAll();
	}

	@Override
	public ActaResponseDto obtenerActaPorId(Long id) {
		ActaResponseDto cached = getCachedValue(CACHE_ACTA_POR_ID, id);
		if (cached != null) return cached;

		String lockKey = "lock:" + CACHE_ACTA_POR_ID + ":" + id;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_ACTA_POR_ID, id);
			if (cached != null) return cached;

			Optional<VwPrActa> oVwPrActa = this.actaRepository.findById(id);
		if(oVwPrActa.isEmpty()) {
			return null;
		}
		VwPrActa vwPrActa = oVwPrActa.get();
		List<ActaResponseDetalleDto> detallesActualizados = new ArrayList<>();
		if(esEleccionPresidencial(vwPrActa.getIdEleccion())) {
			List<MaeCandidato> lstCandidatos = this.maeCandidatoRepository.findByEleccion(new MaeEleccion(vwPrActa.getIdEleccion()));
			manejarDetallesParaPresidencial(vwPrActa, lstCandidatos, detallesActualizados);
		}

		Collections.sort(detallesActualizados, (a,b) -> Objects.equals(a.getNVotos(), b.getNVotos()) ? Integer.compare(a.getNPosicion(), b.getNPosicion()) : Integer.compare(b.getNVotos(), a.getNVotos()));

		List<VwPrActaLineaTiempo> lineaTiempoActualizado = new ArrayList<>();
		if (vwPrActa.getLineaTiempo() != null) {
			List<VwPrActaLineaTiempo> todosOrdenados = vwPrActa.getLineaTiempo().stream()
					.filter(Objects::nonNull)
					.filter(l -> l.getCodigoEstadoActa() != null)
					.sorted(Comparator.comparing(
							VwPrActaLineaTiempo::getFechaRegistro,
							Comparator.nullsLast(Comparator.naturalOrder())))
					.toList();

			Map<String, VwPrActaLineaTiempo> ultimosTYD = new HashMap<>();
			List<VwPrActaLineaTiempo> resultado = new ArrayList<>();
			String ultimoCodigo = null;

			for (VwPrActaLineaTiempo item : todosOrdenados) {
				String codigo = item.getCodigoEstadoActa();

				switch (codigo) {
					case "T":
					case "D":
						ultimosTYD.put(codigo, item);
						break;
					case "E":
					case "H":
					case "C":
						if (!codigo.equals(ultimoCodigo)) {
							resultado.add(item);
						} else {
							resultado.set(resultado.size() - 1, item);
						}
						break;
					default:
						resultado.add(item);
						break;
				}
				ultimoCodigo = codigo;
			}

			if (ultimosTYD.containsKey("T")) resultado.add(ultimosTYD.get("T"));
			if (ultimosTYD.containsKey("D")) resultado.add(ultimosTYD.get("D"));

			lineaTiempoActualizado = resultado.stream()
					.sorted(Comparator.comparing(
							VwPrActaLineaTiempo::getFechaRegistro,
							Comparator.nullsLast(Comparator.naturalOrder())))
					.collect(Collectors.toList());
		}

		List<TabArchivo> lstTabArchivo = this.tabArchivoRepository.findByIdActa(id);
		List<TabArchivoDownDto> lstTabArchivoDownDto = new ArrayList<>();

		if(!lstTabArchivo.isEmpty()) {
			List<TabArchivo> lstTabArchivo1 = lstTabArchivo.stream()
					.filter(archivo -> archivo.getActivo() != null && archivo.getActivo().equals(ACTIVO_ARCHIVO))
					.sorted(Comparator.comparing(TabArchivo::getTipo).thenComparing(Comparator.comparing(TabArchivo::getAudFechaCreacion).reversed()))
			        .toList();
			Long resoucionTotal = lstTabArchivo.stream().filter(f->f.getTipo().equals(ConstantesComunes.TIPO_ARCHIVO_RESOLUCION)
					&& f.getActivo().equals(ACTIVO_ARCHIVO)).count();
			AtomicInteger counter = new AtomicInteger(resoucionTotal.intValue());
			lstTabArchivoDownDto = lstTabArchivo1.stream()
				.map(data -> {						
					TabArchivoDownDto resp = new TabArchivoDownDto();
					resp.setId(data.getId());
					resp.setTipo(data.getTipo());
					resp.setNombre(data.getCNombreOriginal());
					String descripcion = ConstantesComunes.obtenerDescripcion(data.getTipo(), counter);
					resp.setDescripcion(descripcion);
					resp.setDAudFechaCreacion(data.getAudFechaCreacion());
					return resp;
				})
				.toList();
		}
	        
		ActaResponseDto result = ActaResponseDto.builder()
				.id(vwPrActa.getId())
				.idEleccion(vwPrActa.getIdEleccion())
				.descripcionMesa(vwPrActa.getCodigoMesa())
				.codigoMesa(vwPrActa.getCodigoMesa())
				.totalElectoresHabiles(vwPrActa.getTotalElectoresHabiles())
				.totalVotosEmitidos(vwPrActa.getTotalVotosEmitidos())
				.totalVotosValidos(vwPrActa.getTotalVotosValidos())
				.porcentajeParticipacionCiudadana(vwPrActa.getPorcentajeParticipacionCiudadana())
				.ubigeoNivel01(vwPrActa.getUbigeoNombreNivel01())
				.ubigeoNivel02(vwPrActa.getUbigeoNombreNivel02())
				.ubigeoNivel03(vwPrActa.getUbigeoNombreNivel03())
				.centroPoblado(vwPrActa.getCentroPoblado())
				.nombreLocalVotacion(vwPrActa.getNombreLocalVotacion())
				.totalAsistentes(vwPrActa.getTotalAsistentes())
				.codigoEstadoActa(vwPrActa.getCodigoEstadoActa())
				.estadoComputo(vwPrActa.getEstadoComputo())
				.estadoActa(vwPrActa.getEstadoActa())
				.descripcionEstadoActa(vwPrActa.getDescripcionEstadoActa())
				.estadoActaResolucion(vwPrActa.getEstadoActaResolucion())
				.estadoDescripcionActaResolucion(vwPrActa.getEstadoDescripcionActaResolucion())
				.descripcionSubEstadoActa(vwPrActa.getDescripcionSubEstadoActa())
				.detalle(detallesActualizados)
				.lineaTiempo(lineaTiempoActualizado)
				.archivos(lstTabArchivoDownDto)
				.codigoSolucionTecnologica(vwPrActa.getNSolucionTecnologica())
				.descripcionSolucionTecnologica(vwPrActa.getCDescripcionSolucionTecnologica())
				.build();
		if (result != null) putInCache(CACHE_ACTA_POR_ID, id, result);
		return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private boolean esEleccionPresidencial(Long idEleccion) {
		return idEleccion.equals(TipoEleccionEnum.PRESIDENCIAL.getCodigo());
	}

	private void manejarDetallesParaPresidencial(VwPrActa vwPrActa, List<MaeCandidato> lstCandidatos, List<ActaResponseDetalleDto> detallesActualizados) {
	    for (VwPrActaDetalle detalle : vwPrActa.getDetalle()) {
	        List<ActaResponseDetalleCandidatoDto> candidatosAgrupacion = lstCandidatos.stream()
	                .filter(candidato -> candidato.getCargo() == 10 && candidato.getAgrupacionPolitica().getId().equals(Long.parseLong(detalle.getAdAgrupacionPolitica().toString())))
	                .map(candidato -> ActaResponseDetalleCandidatoDto.builder()
	                        .cDocumentoIdentidad(candidato.getDocumentoIdentidad())
	                        .apellidoPaterno(candidato.getApellidoPaterno())
	                        .apellidoMaterno(candidato.getApellidoMaterno())
	                        .nombres(candidato.getNombres())
	                        .build())
	                .toList();
	        ActaResponseDetalleDto d = ActaResponseDetalleDto.builder()
	                .nAgrupacionPolitica(detalle.getAdAgrupacionPolitica())
	                .nPosicion(detalle.getAdPosicion())
	                .cCodigo(detalle.getAdCodigo())
	                .descripcion(detalle.getAdDescripcion())
	                .nVotos(detalle.getAdVotos()!=null?detalle.getAdVotos():0)
	                .estado(detalle.getAdEstado())
	                .nPorcentajeVotosValidos(detalle.getAdPorcentajeVotosValidos())
	                .nPorcentajeVotosEmitidos(detalle.getAdPorcentajeVotosEmitidos())
	                .grafico(detalle.getAdGrafico())
	                .candidato(candidatosAgrupacion)
	                .build();
	        detallesActualizados.add(d);
	    }
	}

	@Override
	public Optional<ActaPaginaResponseDto> obtenerActas(ActaRequestDto filtro, int pagina, int tamanio) {
		String cacheKey = filtro.toString() + ":" + pagina + ":" + tamanio;
		ActaPaginaResponseDto cached = getCachedValue(CACHE_ACTAS, cacheKey);
		if (cached != null) return Optional.of(cached);

		String lockKey = "lock:" + CACHE_ACTAS + ":" + cacheKey;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_ACTAS, cacheKey);
			if (cached != null) return Optional.of(cached);

		Predicate<ActaRequestDto> tieneIdAmbitoGeografico = data -> data.getIdAmbitoGeografico() != null && data.getIdAmbitoGeografico() != 0;
		Predicate<ActaRequestDto> tieneIdUbigeo = data -> data.getIdUbigeo() != null && data.getIdUbigeo() != 0;
		Predicate<ActaRequestDto> tieneCodigoLocalVotacion = data -> data.getCodigoLocalVotacion() != null && data.getCodigoLocalVotacion() != 0;
		
		Pageable pageable = PageRequest.of(pagina, tamanio, Sort.by(Sort.Order.asc("idMesa"), Sort.Order.asc("orden")));
		Page<VwPrActa> lstVwPrActa = null;
		List<VwPrActa> lstVwPrActaTotal = null;
		Optional<ActaPaginaResponseDto> result;
		if (tieneIdAmbitoGeografico.and(tieneIdUbigeo.negate()).and(tieneCodigoLocalVotacion.negate()).test(filtro)) {
			lstVwPrActaTotal = actaRepository.findByIdAmbitoGeografico(filtro.getIdAmbitoGeografico());
			lstVwPrActa = actaRepository.findByIdAmbitoGeografico(filtro.getIdAmbitoGeografico(), pageable);
			result = construirRespuesta(lstVwPrActa,lstVwPrActaTotal);
		} else if (tieneIdAmbitoGeografico.and(tieneIdUbigeo).and(tieneCodigoLocalVotacion.negate()).test(filtro)) {
			lstVwPrActaTotal = actaRepository.findByIdAmbitoGeograficoAndIdUbigeo(filtro.getIdAmbitoGeografico(), filtro.getIdUbigeo());
			lstVwPrActa = actaRepository.findByIdAmbitoGeograficoAndIdUbigeo(filtro.getIdAmbitoGeografico(), filtro.getIdUbigeo(), pageable);
			result = construirRespuesta(lstVwPrActa,lstVwPrActaTotal);
		} else if (tieneIdAmbitoGeografico.and(tieneIdUbigeo).and(tieneCodigoLocalVotacion).test(filtro)) {
			lstVwPrActaTotal = actaRepository.findByIdAmbitoGeograficoAndIdUbigeoAndIdLocalVotacion(filtro.getIdAmbitoGeografico(), filtro.getIdUbigeo(), filtro.getCodigoLocalVotacion());
			lstVwPrActa = actaRepository.findByIdAmbitoGeograficoAndIdUbigeoAndIdLocalVotacion(filtro.getIdAmbitoGeografico(), filtro.getIdUbigeo(), filtro.getCodigoLocalVotacion(), pageable);
			result = construirRespuesta(lstVwPrActa,lstVwPrActaTotal);
		} else {
			result = Optional.empty();
		}
		if (result.isPresent()) putInCache(CACHE_ACTAS, cacheKey, result.get());
		return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	@Override
	public Optional<ActaPaginaResponseDto> obtenerActasObservadas(ActaRequestDto filtro, int pagina, int tamanio) {
		String cacheKey = filtro.toString() + ":" + pagina + ":" + tamanio;
		ActaPaginaResponseDto cached = getCachedValue(CACHE_ACTAS_OBSERVADAS, cacheKey);
		if (cached != null) return Optional.of(cached);

		String lockKey = "lock:" + CACHE_ACTAS_OBSERVADAS + ":" + cacheKey;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_ACTAS_OBSERVADAS, cacheKey);
			if (cached != null) return Optional.of(cached);

		Pageable paginacion = PageRequest.of(pagina, tamanio, Sort.by(Sort.Order.asc("idMesa"), Sort.Order.asc("orden")));
		Page<VwPrActa> lstVwPrActa = null;
		lstVwPrActa = actaRepositoryCustom.obtenerPorEleccionAmbitoGeograficoUbigeoCodigoLocalVotacion(filtro, paginacion);
		Optional<ActaPaginaResponseDto> result = construirRespuesta(lstVwPrActa,null);
		if (result.isPresent()) putInCache(CACHE_ACTAS_OBSERVADAS, cacheKey, result.get());
		return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	@Override
	public List<ActasResponseDto> obtenerActaMesa(ActaMesaRequestDto filtro) {
		List<ActasResponseDto> cached = getCachedValue(CACHE_ACTA_MESA, filtro);
		if (cached != null) return cached;

		String lockKey = "lock:" + CACHE_ACTA_MESA + ":" + filtro;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_ACTA_MESA, filtro);
			if (cached != null) return cached;

		List<ActasResponseDto> result = this.actaRepositoryCustom.obtenerActaMesa(filtro);
		if (result != null && !result.isEmpty()) putInCache(CACHE_ACTA_MESA, filtro, result);
		return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private Optional<ActaPaginaResponseDto> construirRespuesta(Page<VwPrActa> registros, List<VwPrActa> registros1){

		List<ActasResponseDto> actas = registros.getContent().stream()
				.sorted(Comparator
						.comparing(VwPrActa::getIdMesa)
						.thenComparing(VwPrActa::getOrden, Comparator.nullsLast(Integer::compareTo)))
				.map(ActaServiceImpl::mapperActas)
				.toList();
				
		long conteoPendientes=0L;
		long conteoContabilizadas=0L;
		long conteoObservadas=0L;
		if(registros1!=null) {
			conteoPendientes =  registros1.stream().filter(acta -> acta.getDescripcionEstadoActa()!=null && acta.getCodigoEstadoActa().equals("P")).count();
			conteoContabilizadas = registros1.stream().filter(acta -> acta.getDescripcionEstadoActa()!=null && acta.getCodigoEstadoActa().equals("C")).count();
			conteoObservadas = registros1.stream().filter(acta -> acta.getDescripcionEstadoActa()!=null && acta.getCodigoEstadoActa().equals("E")).count();
		}
		return Optional.of(ActaPaginaResponseDto.builder()
				.content(actas)
				.paginaActual(registros.getNumber())
				.totalPaginas(registros.getTotalPages())
				.totalRegistros(registros.getTotalElements())
				.contabilizada(conteoContabilizadas)
				.observada(conteoObservadas)
				.pendiente(conteoPendientes)
				.build());
	}
	
	
	private static ActasResponseDto mapperActas(VwPrActa registro) {

		return ActasResponseDto.builder()
				.id(registro.getId())
				.idMesa(registro.getIdMesa())
				.codigoMesa(registro.getCodigoMesa())
				.numeroCopia(registro.getNumeroCopia())
				.idAmbitoGeografico(registro.getIdAmbitoGeografico())
				.idUbigeo(registro.getIdUbigeo())
				.idEleccion(registro.getIdEleccion())
				.estadoActa(registro.getEstadoActa())
				.estadoComputo(registro.getEstadoComputo())
				.codigoEstadoActa(registro.getCodigoEstadoActa())
				.descripcionEstadoActa(registro.getDescripcionEstadoActa())
				.build();
	}

	@SuppressWarnings("unchecked")
	private <T> T getCachedValue(String cacheName, Object key) {
		Cache cache = cacheManager.getCache(cacheName);
		if (cache != null) {
			Cache.ValueWrapper wrapper = cache.get(key);
			if (wrapper != null) {
				return (T) wrapper.get();
			}
		}
		return null;
	}

	private void evictCache(String cacheName, Object key) {
		Cache cache = cacheManager.getCache(cacheName);
		if (cache != null) {
			cache.evict(key);
		}
	}

	private void putInCache(String cacheName, Object key, Object value) {
		Cache cache = cacheManager.getCache(cacheName);
		if (cache != null) {
			cache.put(key, value);
		}
	}

}
