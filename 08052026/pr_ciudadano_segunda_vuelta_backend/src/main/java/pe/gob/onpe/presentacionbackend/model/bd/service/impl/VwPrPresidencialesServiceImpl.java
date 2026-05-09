package pe.gob.onpe.presentacionbackend.model.bd.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import pe.gob.onpe.presentacionbackend.model.bd.documents.*;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.VwPrPresidencialesRepository;
import pe.gob.onpe.presentacionbackend.model.bd.service.VwPrPresidencialesService;
import pe.gob.onpe.presentacionbackend.model.dto.eleccionpresidencial.*;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static pe.gob.onpe.presentacionbackend.utils.ConstantesComunes.OP_ESTADO_NOPARTICIPA;

@Service
@Slf4j
@RequiredArgsConstructor
public class VwPrPresidencialesServiceImpl implements VwPrPresidencialesService {

	private static final String CADENA_INICIO = "(?i).*";
	private static final String CADENA_FIN = ".*";
	public static final String ELECCION = "eleccion";
	public static final String AMBITO_GEOGRAFICO = "ambito_geografico";
	public static final String UBIGEO_NIVEL_01 = "ubigeo_nivel_01";
	public static final String UBIGEO_NIVEL_02 = "ubigeo_nivel_02";
	public static final String UBIGEO_NIVEL_03 = "ubigeo_nivel_03";

	private static final String CACHE_UBICACION_GEOGRAFICA = "eleccion_presidencial_ubicacion_geografica_cache";
	private static final String CACHE_UBICACION_GEOGRAFICA_NOMBRE = "eleccion_presidencial_ubicacion_geografica_nombre_cache";
	private static final String CACHE_ORGANIZACION_POLITICA = "eleccion_presidencial_organizacion_politica_cache";

	private final VwPrPresidencialesRepository vwPrPresidencialesRepository;
	private final CacheManager cacheManager;
	private final RedissonClient redissonClient;

	@Override
	public void save(VwPrPresidenciales k) {
		this.vwPrPresidencialesRepository.save(k);
	}

	@Override
	public void saveAll(List<VwPrPresidenciales> k) {
		this.vwPrPresidencialesRepository.saveAll(k);
	}

	@Override
	public void deleteAll() {
		this.vwPrPresidencialesRepository.deleteAll();
	}

	@Override
	public List<VwPrPresidenciales> findAll() {
		return this.vwPrPresidencialesRepository.findAll();
	}

	@Override
	public List<ParticipantePresidencialDto> listarParticipantesUbicacionGeografica(FiltroEleccionPresidencialDto filtros) {
		// 1. Fast path: cache hit sin adquirir lock
		List<ParticipantePresidencialDto> cachedResult = getCachedValue(CACHE_UBICACION_GEOGRAFICA, filtros);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_UBICACION_GEOGRAFICA, filtros);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		// 2. Cache miss: adquirir lock distribuido por key especifica
		String lockKey = "lock:" + CACHE_UBICACION_GEOGRAFICA + ":" + filtros.toString();
		RLock lock = redissonClient.getLock(lockKey);
		try {
			// Espera hasta 10s para adquirir el lock; lo mantiene max 30s
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			// 3. Double-check: otro thread pudo haber llenado el cache mientras esperabamos
			cachedResult = getCachedValue(CACHE_UBICACION_GEOGRAFICA, filtros);
			if (cachedResult != null && cachedResult.isEmpty()) {
				evictCache(CACHE_UBICACION_GEOGRAFICA, filtros);
				cachedResult = null;
			}
			if (cachedResult != null) {
				return cachedResult;
			}

			// 4. Solo 1 thread llega aqui: consultar MongoDB
			Predicate<FiltroEleccionPresidencialDto> tieneEleccionAndFiltro = data ->
					data.getTipoFiltro()!= null && !data.getTipoFiltro().isEmpty()
							&& data.getIdEleccion() != null && data.getIdEleccion() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneAmbito = data ->  data.getIdAmbitoGeografico()!=null && data.getIdAmbitoGeografico() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo1 = data -> data.getUbigeoNivel1()!= null && data.getUbigeoNivel1() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo2 = data -> data.getUbigeoNivel2()!= null && data.getUbigeoNivel2() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo3 = data -> data.getUbigeoNivel3()!= null && data.getUbigeoNivel3() != 0;

			List<VwPrPresidenciales> registros = null;
			List<ParticipantePresidencialDto> result;
			if(tieneEleccionAndFiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(filtros.getIdEleccion(), filtros.getTipoFiltro());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeografico(filtros.getIdEleccion(), filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1(),filtros.getUbigeoNivel2());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1(),filtros.getUbigeoNivel2(),filtros.getUbigeoNivel3());
				result = construirRespuesta(registros,1,null);
			} else {
				log.info("Servicio eleccion presidencial - listarParticipantesUbicacionGeografica, se retorna vacio - request no mapeado: " + filtros);
				result = Collections.emptyList();
			}

			if (!result.isEmpty()) {
				putInCache(CACHE_UBICACION_GEOGRAFICA, filtros, result);
			}
			return result;

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			log.error("Lock interrumpido en listarParticipantesUbicacionGeografica: {}", e.getMessage());
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) {
				lock.unlock();
			}
		}
	}

	@Override
	public List<ParticipantePresidencialDto> listarParticipantesUbicacionGeograficaNombre(FiltroEleccionPresidencialDto filtros) {
		// 1. Fast path: cache hit sin adquirir lock
		List<ParticipantePresidencialDto> cachedResult = getCachedValue(CACHE_UBICACION_GEOGRAFICA_NOMBRE, filtros);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_UBICACION_GEOGRAFICA_NOMBRE, filtros);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		// 2. Cache miss: adquirir lock distribuido por key especifica
		String lockKey = "lock:" + CACHE_UBICACION_GEOGRAFICA_NOMBRE + ":" + filtros.toString();
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			// 3. Double-check
			cachedResult = getCachedValue(CACHE_UBICACION_GEOGRAFICA_NOMBRE, filtros);
			if (cachedResult != null && cachedResult.isEmpty()) {
				evictCache(CACHE_UBICACION_GEOGRAFICA_NOMBRE, filtros);
				cachedResult = null;
			}
			if (cachedResult != null) {
				return cachedResult;
			}

			// 4. Solo 1 thread llega aqui: consultar MongoDB
			Predicate<FiltroEleccionPresidencialDto> tieneEleccionAndFiltro = data ->
					data.getTipoFiltro()!= null && !data.getTipoFiltro().isEmpty()
							&& data.getIdEleccion() != null && data.getIdEleccion() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneAmbito = data -> data.getIdAmbitoGeografico()!=null && data.getIdAmbitoGeografico() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo1 = data -> data.getUbigeoNivel1()!= null && data.getUbigeoNivel1() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo2 = data -> data.getUbigeoNivel2()!= null && data.getUbigeoNivel2() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo3 = data -> data.getUbigeoNivel3()!= null && data.getUbigeoNivel3() != 0;

			List<VwPrPresidenciales> registros = null;
			List<ParticipantePresidencialDto> result;
			if(tieneEleccionAndFiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(filtros.getIdEleccion(), filtros.getTipoFiltro());
				result = construirRespuesta(registros,null, filtros.getNombreApellidoPartido());
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeografico(filtros.getIdEleccion(), filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico());
				result = construirRespuesta(registros,null, filtros.getNombreApellidoPartido());
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1());
				result = construirRespuesta(registros,null, filtros.getNombreApellidoPartido());
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1(),filtros.getUbigeoNivel2());
				result = construirRespuesta(registros,null, filtros.getNombreApellidoPartido());
			} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1(),filtros.getUbigeoNivel2(),filtros.getUbigeoNivel3());
				result = construirRespuesta(registros,null, filtros.getNombreApellidoPartido());
			} else {
				log.info("Servicio eleccion presidencial - listarParticipantesUbicacionGeograficaNombre, se retorna vacio - request no mapeado: " + filtros);
				result = Collections.emptyList();
			}

			if (!result.isEmpty()) {
				putInCache(CACHE_UBICACION_GEOGRAFICA_NOMBRE, filtros, result);
			}
			return result;

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			log.error("Lock interrumpido en listarParticipantesUbicacionGeograficaNombre: {}", e.getMessage());
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) {
				lock.unlock();
			}
		}
	}

	@Override
	public List<ParticipantePresidencialDto> listarParticipantesOrganizacionPolitica(FiltroEleccionPresidencialDto filtros) {
		// 1. Fast path: cache hit sin adquirir lock
		List<ParticipantePresidencialDto> cachedResult = getCachedValue(CACHE_ORGANIZACION_POLITICA, filtros);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_ORGANIZACION_POLITICA, filtros);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		// 2. Cache miss: adquirir lock distribuido por key especifica
		String lockKey = "lock:" + CACHE_ORGANIZACION_POLITICA + ":" + filtros.toString();
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			// 3. Double-check
			cachedResult = getCachedValue(CACHE_ORGANIZACION_POLITICA, filtros);
			if (cachedResult != null && cachedResult.isEmpty()) {
				evictCache(CACHE_ORGANIZACION_POLITICA, filtros);
				cachedResult = null;
			}
			if (cachedResult != null) {
				return cachedResult;
			}

			// 4. Solo 1 thread llega aqui: consultar MongoDB
			Predicate<FiltroEleccionPresidencialDto> tieneEleccionAndFiltroop = data ->
					data.getTipoFiltro()!= null && !data.getTipoFiltro().isEmpty()
							&& data.getIdEleccion() != null && data.getIdEleccion() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneAmbitoop = data -> data.getIdAmbitoGeografico()!=null && data.getIdAmbitoGeografico() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo1op = data -> data.getUbigeoNivel1()!= null && data.getUbigeoNivel1() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo2op = data -> data.getUbigeoNivel2()!= null && data.getUbigeoNivel2() != 0;
			Predicate<FiltroEleccionPresidencialDto> tieneUbigeo3op = data -> data.getUbigeoNivel3()!= null && data.getUbigeoNivel3() != 0;

			List<VwPrPresidenciales> registros = null;
			List<ParticipantePresidencialDto> result;
			if(tieneEleccionAndFiltroop.and(tieneAmbitoop.negate()).and(tieneUbigeo1op.negate()).and(tieneUbigeo2op.negate()).and(tieneUbigeo3op.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(filtros.getIdEleccion(), filtros.getTipoFiltro());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltroop.and(tieneAmbitoop).and(tieneUbigeo1op.negate()).and(tieneUbigeo2op.negate()).and(tieneUbigeo3op.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeografico(filtros.getIdEleccion(), filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltroop.and(tieneAmbitoop).and(tieneUbigeo1op).and(tieneUbigeo2op.negate()).and(tieneUbigeo3op.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltroop.and(tieneAmbitoop).and(tieneUbigeo1op).and(tieneUbigeo2op).and(tieneUbigeo3op.negate()).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1(),filtros.getUbigeoNivel2());
				result = construirRespuesta(registros,1,null);
			} else if(tieneEleccionAndFiltroop.and(tieneAmbitoop).and(tieneUbigeo1op).and(tieneUbigeo2op).and(tieneUbigeo3op).test(filtros)){
				registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel1(),filtros.getUbigeoNivel2(),filtros.getUbigeoNivel3());
				result = construirRespuesta(registros,1,null);
			} else {
				log.info("Servicio eleccion presidencial - listarParticipantesOrganizacionPolitica, se retorna vacio - request no mapeado: " + filtros);
				result = Collections.emptyList();
			}

			if (!result.isEmpty()) {
				putInCache(CACHE_ORGANIZACION_POLITICA, filtros, result);
			}
			return result;

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			log.error("Lock interrumpido en listarParticipantesOrganizacionPolitica: {}", e.getMessage());
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) {
				lock.unlock();
			}
		}
	}

	private List<ParticipantePresidencialDto> construirRespuesta(List<VwPrPresidenciales> registros, Integer grafico, String nombreApellidoAgrupacion){

		if(registros.isEmpty()) {
			return Collections.emptyList();
		} else if(registros.size() > 1) {
			log.info("Los filtros indicados no corresponden a un registro en la bd PR, size: {} ", registros.size());
			return Collections.emptyList();
		}
		List<VwPrEleccionBaseDetalle> detallePresi = registros.get(0).getDetalle().stream()
				.filter(data -> data.getVotos() != null)
				.filter(data -> null != data.getEstado())
				.filter(data -> !data.getEstado().equals(OP_ESTADO_NOPARTICIPA))
				.filter(data -> data.getEstado().compareTo(1) == 0)
				//.distinct()
				.sorted(Comparator.comparingInt(VwPrEleccionBaseDetalle::getVotos)
						.reversed()
						.thenComparingInt(VwPrEleccionBaseDetalle::getPosicion))
				.toList();
		if(grafico != null) {
			detallePresi = detallePresi.stream().filter(data -> data.getGrafico().compareTo(grafico) == 0).toList();
		}
		if(nombreApellidoAgrupacion != null && !nombreApellidoAgrupacion.isEmpty()) {
			detallePresi = detallePresi.stream()
					 .filter(data -> data.getGrafico().compareTo(1) == 0)
					 .filter(data ->
						data.getDescripcion().matches(CADENA_INICIO + nombreApellidoAgrupacion + CADENA_FIN)
						|| data.getCandidato().stream()
								.anyMatch(candidato ->
									   candidato.getNombres().matches(CADENA_INICIO + nombreApellidoAgrupacion + CADENA_FIN)
									|| candidato.getApellidoMaterno().matches(CADENA_INICIO + nombreApellidoAgrupacion + CADENA_FIN)
									|| candidato.getApellidoPaterno().matches(CADENA_INICIO + nombreApellidoAgrupacion + CADENA_FIN))
					 ).toList();
		}

		return  detallePresi.stream().map(VwPrPresidencialesServiceImpl::mapperCampos)
				.toList();
	}
	
	private static ParticipantePresidencialDto mapperCampos(VwPrEleccionBaseDetalle registro){
		VwPrEleccionBaseDetalleCandidato candidatoBd = null;
		String nombreCompletoCandidato = "";
		String dniCandidato = "";
		if(!registro.getCandidato().isEmpty()) {
			candidatoBd =  registro.getCandidato().get(0);
			nombreCompletoCandidato = candidatoBd.getNombres() + " " + candidatoBd.getApellidoPaterno() + " " + candidatoBd.getApellidoMaterno();
			dniCandidato = candidatoBd.getDocumentoIdentidad();
		}

		return ParticipantePresidencialDto.builder()
				.totalVotosValidos(registro.getVotos() != null ? registro.getVotos() : 0)
				.porcentajeVotosEmitidos(registro.getPorcentajeVotosEmitidos())
				.porcentajeVotosValidos(registro.getPorcentajeVotosValidos())
				.codigoAgrupacionPolitica(registro.getAgrupacionPolitica().toString())
				.nombreAgrupacionPolitica(registro.getDescripcion())
				.nombreCandidato(nombreCompletoCandidato)
				.dniCandidato(dniCandidato)
				.build();
	}

	VwPrPresidenciales mapperCamposActualizar(VwPrPresidenciales registroNuevo, VwPrPresidenciales registroActual,Long idActa, String usuario){
		VwPrEleccionBaseServiceImpl.mapeoCamposActualizar(registroNuevo, registroActual);
		registroActual.setHistorico(obtenerHistoricos(registroActual,idActa,usuario));
		return registroActual;
	}

	private List<VwPrPresidencialesHistorico> obtenerHistoricos(VwPrPresidenciales vistaPresidencialActual, Long acta, String usuario) {

		List<VwPrPresidencialesHistorico> historicoTotal;
		if (vistaPresidencialActual.getHistorico() != null) {
			historicoTotal = vistaPresidencialActual.getHistorico();
			historicoTotal.add(this.mapperPresidencialHistorico(vistaPresidencialActual,acta,usuario));
		} else {
			historicoTotal = Collections.singletonList(this.mapperPresidencialHistorico(vistaPresidencialActual, acta, usuario));
		}
		return historicoTotal;
	}

	private VwPrPresidencialesHistorico mapperPresidencialHistorico(VwPrPresidenciales presidencialActual, Long acta, String usuario) {
		List<VwPrEleccionBaseDetalle> detalleList = Collections.emptyList();
		if(presidencialActual.getDetalle() != null) {
			detalleList = presidencialActual.getDetalle().stream()
					.map(data -> {
						List<VwPrEleccionBaseDetalleCandidato> candidatoList = Collections.emptyList();
						if(data.getCandidato() != null ) {
							candidatoList = data.getCandidato().stream()
									.map(candidato -> {
										VwPrEleccionBaseDetalleCandidato dataPresih = new VwPrEleccionBaseDetalleCandidato();
												dataPresih.setNombres(candidato.getNombres());
												dataPresih.setApellidoPaterno(candidato.getApellidoMaterno());
												dataPresih.setApellidoMaterno(candidato.getApellidoPaterno());
												dataPresih.setCargo(candidato.getCargo());
												dataPresih.setDocumentoIdentidad(candidato.getDocumentoIdentidad());
										return dataPresih;
									})
									.toList();
						}
						VwPrEleccionBaseDetalle detallepresih = new VwPrEleccionBaseDetalle();
			            detallepresih.setAgrupacionPolitica(data.getAgrupacionPolitica());
			            detallepresih.setCodigo(data.getCodigo());
			            detallepresih.setEstado(data.getEstado());
			            detallepresih.setPorcentajeVotosEmitidos(data.getPorcentajeVotosEmitidos());
			            detallepresih.setPorcentajeVotosValidos(data.getPorcentajeVotosValidos());
			            detallepresih.setDescripcion(data.getDescripcion());
			            detallepresih.setVotos(data.getVotos());
			            detallepresih.setGrafico(data.getGrafico());
			            detallepresih.setPosicion(data.getPosicion());
			            detallepresih.setCandidato(candidatoList);
			            return detallepresih;
					})
					.toList();
		}
		return VwPrPresidencialesHistorico.builder()
				.id(presidencialActual.getId())
				.acta(acta)
				.totalElectoresHabiles(presidencialActual.getTotalElectoresHabiles())
				.totalActas(presidencialActual.getTotalActas())
				.participacionCiudadana(presidencialActual.getParticipacionCiudadana())
				.porcentajeParticipacionCiudadana(presidencialActual.getPorcentajeParticipacionCiudadana())
				.actasContabilizadas(presidencialActual.getActasContabilizadas())
				.porcentajeActasContabilizadas(presidencialActual.getPorcentajeActasContabilizadas())
				.actasObservadasEnviadas(presidencialActual.getActasObservadasEnviadas())
				.porcentajeActasObservadasEnviadas(presidencialActual.getPorcentajeActasObservadasEnviadas())
				.actasPendientes(presidencialActual.getActasPendientes())
				.porcentajeActasPendientes(presidencialActual.getPorcentajeActasPendientes())
				.totalVotosEmitidos(presidencialActual.getTotalVotosEmitidos())
				.totalVotosValidos(presidencialActual.getTotalVotosValidos())
				.audUsuarioModificacion(usuario)
				.audFechaModificacion(new Date())
				.detalle(detalleList)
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
