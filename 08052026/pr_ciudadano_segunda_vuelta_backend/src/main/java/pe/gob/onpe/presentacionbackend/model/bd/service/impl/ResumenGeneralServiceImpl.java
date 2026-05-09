package pe.gob.onpe.presentacionbackend.model.bd.service.impl;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import pe.gob.onpe.presentacionbackend.model.bd.documents.*;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.*;
import pe.gob.onpe.presentacionbackend.model.bd.service.ResumenGeneralService;
import pe.gob.onpe.presentacionbackend.model.dto.actas.ActaMapaCalorRequestDto;
import pe.gob.onpe.presentacionbackend.model.dto.actas.ActaMapaCalorResponseDto;
import pe.gob.onpe.presentacionbackend.model.dto.resumengeneral.*;
import pe.gob.onpe.presentacionbackend.utils.enums.TipoEleccionEnum;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

@RequiredArgsConstructor
@Service
public class ResumenGeneralServiceImpl implements ResumenGeneralService {

	public static final String DISTRITO_ELECTORAL = "distrito_electoral";

	private static final String CACHE_TOTALES_POR_ELECCION = "resumen_totales_por_eleccion_cache";
	private static final String CACHE_PARTICIPANTES_POR_ELECCION = "resumen_participantes_por_eleccion_cache";
	private static final String CACHE_MAPA_CALOR = "resumen_mapa_calor_cache";
	private static final String CACHE_ELECCIONES = "resumen_elecciones_cache";

	private final MaeResumenGeneralRepositoryCustom resumenGeneralRepositoryCustom;
	private final VwPrPresidencialesRepository vwPrPresidencialesRepository;
	private final MaeFechaRepository maeFechaRepository;
	private final DetUbigeoEleccionRepository detUbigeoEleccionRepository;
	private final MongoOperations primaryMongo;
	private final CacheManager cacheManager;
	private final RedissonClient redissonClient;


	@Override
	public Optional<ActaEleccionDto> obtenerTotalesPorEleccion(FiltroActaEleccionDto filtros) {
		if (filtros.getTipoFiltro().equals(DISTRITO_ELECTORAL) && filtros.getIdDistritoElectoral() != null && filtros.getIdDistritoElectoral().compareTo(0) == 0) {
			filtros.setIdDistritoElectoral(15);
		}

		ActaEleccionDto cachedResult = getCachedValue(CACHE_TOTALES_POR_ELECCION, filtros);
		if (cachedResult != null) {
			return Optional.of(cachedResult);
		}

		String lockKey = "lock:" + CACHE_TOTALES_POR_ELECCION + ":" + filtros;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_TOTALES_POR_ELECCION, filtros);
			if (cachedResult != null) {
				return Optional.of(cachedResult);
			}

		Predicate<FiltroActaEleccionDto> tieneEleccionAndFiltro = data ->data.getTipoFiltro()!= null && !data.getTipoFiltro().isEmpty() && data.getIdEleccion() != null && data.getIdEleccion() != 0;
		Predicate<FiltroActaEleccionDto> tieneAmbito= data -> data.getIdAmbitoGeografico()!=null && data.getIdAmbitoGeografico() != 0;
		Predicate<FiltroActaEleccionDto> tieneUbigeo1 = data -> data.getIdUbigeoDepartamento()!= null && data.getIdUbigeoDepartamento() != 0;
		Predicate<FiltroActaEleccionDto> tieneUbigeo2 = data -> data.getIdUbigeoProvincia()!= null && data.getIdUbigeoProvincia() != 0;
		Predicate<FiltroActaEleccionDto> tieneUbigeo3 = data -> data.getIdUbigeoDistrito()!= null && data.getIdUbigeoDistrito() != 0;

		Optional<ActaEleccionDto> dto;
		List<VwPrPresidenciales> lstPresidencial;

		switch (TipoEleccionEnum.obtenerDescripcion(filtros.getIdEleccion().longValue())) {
			case "Presidencial":
				lstPresidencial = obtenerResumenPresidencial(tieneEleccionAndFiltro,tieneAmbito,tieneUbigeo1,tieneUbigeo2,tieneUbigeo3,filtros);
				dto = optPresidencial(lstPresidencial);
				break;
			default:
				dto = Optional.empty();
		}
		dto.ifPresent(this::calculaPorcentageTotalVotosEmitidosValidos);
		asignarUbigeoPorDefectoPorEleccion(dto,filtros.getIdEleccion());
		asignarFechaProceso(dto);
		if (dto.isPresent()) {
			putInCache(CACHE_TOTALES_POR_ELECCION, filtros, dto.get());
		}
        return dto;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private void calculaPorcentageTotalVotosEmitidosValidos(ActaEleccionDto actaEleccionDto){
		if(actaEleccionDto.getTotalVotosEmitidos() != null){
			actaEleccionDto.setPorcentajeVotosEmitidos(actaEleccionDto.getTotalVotosEmitidos() == 0 ? 0 : 100);
			actaEleccionDto.setPorcentajeVotosValidos(actaEleccionDto.getTotalVotosEmitidos() == 0 ? 0 : 100);
		}else{
			actaEleccionDto.setPorcentajeVotosEmitidos(0);
			actaEleccionDto.setPorcentajeVotosValidos(0);
		}
	}

	private void asignarUbigeoPorDefectoPorEleccion(Optional<ActaEleccionDto> dto,Integer idEleccion){
		if(dto.isPresent()) {

			if(idEleccion == 7 ) { // revocatoria distrital

				// Obtener la lista completa
				List<DetUbigeoEleccion> ubigeosEleccion = detUbigeoEleccionRepository.findByEleccion(
						new MaeEleccion(Long.valueOf(idEleccion))
				);
				// Filtrar los elementos que tengan al menos 5 caracteres en el idUbigeo
				List<DetUbigeoEleccion> filtrados = ubigeosEleccion.stream()
						.filter(dato -> dato.getIdUbigeo().toString().length() >= 5)
						.toList();
				// Obtener uno aleatorio si la lista no está vacía
				if (!filtrados.isEmpty()) {
					SecureRandom secureRandom = new SecureRandom();
					int indexAleatorio = secureRandom.nextInt(filtrados.size());
					Long idUbigeoAleatorio = filtrados.get(indexAleatorio).getIdUbigeo();

					String idUbigeo = idUbigeoAleatorio.toString().trim();
					Map<Integer, String> niveles = generarNiveles(idUbigeo);

					dto.get().setIdUbigeoDepartamento(Long.parseLong(niveles.get(1)));
					dto.get().setIdUbigeoProvincia(Long.parseLong(niveles.get(2)));
					dto.get().setIdUbigeoDistrito(Long.parseLong(niveles.get(3)));
				} else {
					// Valores por defecto
					dto.get().setIdUbigeoDepartamento(250000L);
					dto.get().setIdUbigeoProvincia(250200L);
					dto.get().setIdUbigeoDistrito(250206L);
				}

			} else { // eleccion general
				dto.get().setIdUbigeoDepartamento(Long.parseLong("140000"));
				dto.get().setIdUbigeoProvincia(Long.parseLong("140100"));
				dto.get().setIdUbigeoDistrito(Long.parseLong("140101"));
				dto.get().setIdUbigeoDistritoElectoral(15);
			}
		}
	}

	private static Map<Integer,String> generarNiveles(String cadena) {
		// Asegurar que la cadena tenga 6 dígitos
		String padded = String.format("%6s", cadena).replace(' ', '0');

		Map<Integer,String> niveles = new HashMap<>();

		// Primer nivel: primeros 2 dígitos + "0000"
		String nivel1 = padded.substring(0, 2) + "0000";

		// Segundo nivel: primeros 4 dígitos + "00"
		String nivel2 = padded.substring(0, 4) + "00";

		// Tercer nivel: el número completo de 6 dígitos

        niveles.put(1,nivel1);
		niveles.put(2,nivel2);
		niveles.put(3, padded);

		return niveles;
	}

	private void asignarFechaProceso(Optional<ActaEleccionDto> actaEleccionDto){
		if(actaEleccionDto.isPresent()) {
			MaeFecha fechaProceso = maeFechaRepository.findById(1).orElse(MaeFecha.builder().fechaProceso(new Date()).build());
			actaEleccionDto.get().setFechaActualizacion(fechaProceso.getFechaProceso());
		}

	}
	
	private Optional<ActaEleccionDto> optPresidencial(List<VwPrPresidenciales> lstaEleccion){
		return Optional.ofNullable(lstaEleccion)
				  .filter(lista -> !lista.isEmpty())
				  .map(registro -> ActaEleccionDto.builder()
				    .actasContabilizadas(registro.get(0).getPorcentajeActasContabilizadas())
				    .contabilizadas(registro.get(0).getActasContabilizadas())
				    .totalActas(registro.get(0).getTotalActas())
				    .participacionCiudadana(registro.get(0).getPorcentajeParticipacionCiudadana())
				    .actasEnviadasJee(registro.get(0).getPorcentajeActasObservadasEnviadas())
				    .enviadasJee(registro.get(0).getActasObservadasEnviadas())
				    .actasPendientesJee(registro.get(0).getPorcentajeActasPendientes())
				    .pendientesJee(registro.get(0).getActasPendientes())
				    .fechaActualizacion(registro.get(0).getAudFechaModificacion())
				    .totalVotosEmitidos(registro.get(0).getTotalVotosEmitidos())
				    .totalVotosValidos(registro.get(0).getTotalVotosValidos())
				    .build()
				  );
	}
	
	private List<VwPrPresidenciales> obtenerResumenPresidencial(
			Predicate<FiltroActaEleccionDto> tieneEleccionAndFiltro,
			 Predicate<FiltroActaEleccionDto> tieneAmbito,
			 Predicate<FiltroActaEleccionDto> tieneUbigeo1,
			 Predicate<FiltroActaEleccionDto> tieneUbigeo2,
			 Predicate<FiltroActaEleccionDto> tieneUbigeo3,
			 FiltroActaEleccionDto filtros) {

		if(tieneEleccionAndFiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			return vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(filtros.getIdEleccion(), filtros.getTipoFiltro());
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			return vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeografico(filtros.getIdEleccion(), filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico());
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			return vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getIdUbigeoDepartamento());
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).test(filtros)){
			return vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getIdUbigeoDepartamento(),filtros.getIdUbigeoProvincia());
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).test(filtros)){
			return vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(filtros.getIdEleccion(),filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getIdUbigeoDepartamento(),filtros.getIdUbigeoProvincia(),filtros.getIdUbigeoDistrito());
		}
		return Collections.emptyList();
		
	}

	@Override
	public List<ParticipanteDto> listarParticipantesPorEleccion(FiltroParticipanteDto filtros) {
		List<ParticipanteDto> cachedResult = getCachedValue(CACHE_PARTICIPANTES_POR_ELECCION, filtros);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_PARTICIPANTES_POR_ELECCION, filtros);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		String lockKey = "lock:" + CACHE_PARTICIPANTES_POR_ELECCION + ":" + filtros;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_PARTICIPANTES_POR_ELECCION, filtros);
			if (cachedResult != null && !cachedResult.isEmpty()) {
				return cachedResult;
			}
			List<ParticipanteDto> result = this.resumenGeneralRepositoryCustom.listarParticipantesPorEleccion(filtros);
			if (!result.isEmpty()) {
				putInCache(CACHE_PARTICIPANTES_POR_ELECCION, filtros, result);
			}
			return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	@Override
	public List<ActaMapaCalorResponseDto>  	listarMapaCalor(ActaMapaCalorRequestDto filtros, String actaCodigoEstado) {
		String cacheKey = filtros.toString() + ":" + actaCodigoEstado;
		List<ActaMapaCalorResponseDto> cachedResult = getCachedValue(CACHE_MAPA_CALOR, cacheKey);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_MAPA_CALOR, cacheKey);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		String lockKey = "lock:" + CACHE_MAPA_CALOR + ":" + cacheKey;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_MAPA_CALOR, cacheKey);
			if (cachedResult != null && !cachedResult.isEmpty()) {
				return cachedResult;
			}
			Predicate<ActaMapaCalorRequestDto> tieneEleccionAndFiltro = data ->
					data.getTipoFiltro()!= null && !data.getTipoFiltro().isEmpty()
							&& data.getIdEleccion() != null && data.getIdEleccion() != 0;
			Predicate<ActaMapaCalorRequestDto> tieneAmbito= data -> data.getIdAmbitoGeografico()!=null && data.getIdAmbitoGeografico() != 0;
			Predicate<ActaMapaCalorRequestDto> tieneUbigeo1 = data -> data.getUbigeoNivel01()!= null && data.getUbigeoNivel01() != 0;
			Predicate<ActaMapaCalorRequestDto> tieneUbigeo2 = data -> data.getUbigeoNivel02()!= null && data.getUbigeoNivel02() != 0;
			Predicate<ActaMapaCalorRequestDto> tieneUbigeo3 = data -> data.getUbigeoNivel03()!= null && data.getUbigeoNivel03() != 0;

			List<ActaMapaCalorResponseDto> result = switch (TipoEleccionEnum.obtenerDescripcion(filtros.getIdEleccion().longValue())) {
				case "Presidencial" -> obtenerDataPresidencial(tieneEleccionAndFiltro,tieneAmbito,tieneUbigeo1,tieneUbigeo2,tieneUbigeo3,filtros,actaCodigoEstado);
				default -> Collections.emptyList();
			};
			if (!result.isEmpty()) {
				putInCache(CACHE_MAPA_CALOR, cacheKey, result);
			}
			return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private List<ActaMapaCalorResponseDto> obtenerDataPresidencial(Predicate<ActaMapaCalorRequestDto> tieneEleccionAndFiltro,
										 Predicate<ActaMapaCalorRequestDto> tieneAmbito,
										 Predicate<ActaMapaCalorRequestDto> tieneUbigeo1,
										 Predicate<ActaMapaCalorRequestDto> tieneUbigeo2,
										 Predicate<ActaMapaCalorRequestDto> tieneUbigeo3,
										 ActaMapaCalorRequestDto filtros,
										 String actaCodigoEstado) {

		String tipoFiltro = obtenerTipoFiltro(filtros.getTipoFiltro());

		List<VwPrPresidenciales> registros = null;
		if(tieneEleccionAndFiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(filtros.getIdEleccion(), tipoFiltro);
			return  construirRespuestaPresidencial(registros,filtros.getCodigoAgrupacionPolitica(),actaCodigoEstado);
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeografico(filtros.getIdEleccion(), tipoFiltro,filtros.getIdAmbitoGeografico());
			return  construirRespuestaPresidencial(registros,filtros.getCodigoAgrupacionPolitica(),actaCodigoEstado);
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(filtros.getIdEleccion(),tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01());
			return  construirRespuestaPresidencial(registros,filtros.getCodigoAgrupacionPolitica(),actaCodigoEstado);
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).test(filtros)){
			registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(filtros.getIdEleccion(),tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02());
			return  construirRespuestaPresidencial(registros,filtros.getCodigoAgrupacionPolitica(),actaCodigoEstado);
		} else if(tieneEleccionAndFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).test(filtros)){
			registros = vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(filtros.getIdEleccion(),tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(),filtros.getUbigeoNivel03());
			return construirRespuestaPresidencial(registros,filtros.getCodigoAgrupacionPolitica(),actaCodigoEstado);
		} else {
			return Collections.emptyList();
		}
	}

	private List<ActaMapaCalorResponseDto> construirRespuestaPresidencial(List<VwPrPresidenciales> registros,Integer codigoAgrupacionPolitica, String actaCodigoEstado){

		return  registros.stream()
				.map(data -> ResumenGeneralServiceImpl.mapperMapaCalorGenerico(data,codigoAgrupacionPolitica, actaCodigoEstado))
				.toList();
	}
	
	private static ActaMapaCalorResponseDto mapperMapaCalorGenerico(VwPrEleccionBase registroResumen, Integer codigoAgrupacionPolitica, String actaCodigoEstado){
		ParticipanteDto participante = null;
		if(codigoAgrupacionPolitica != null && codigoAgrupacionPolitica.compareTo(0) != 0) {
			Optional<VwPrEleccionBaseDetalle> deltalleDiputado = registroResumen.getDetalle().stream()
					.filter(detalle -> detalle.getAgrupacionPolitica().compareTo(codigoAgrupacionPolitica) == 0)
					.findAny();

			if(deltalleDiputado.isPresent()){
				participante = ParticipanteDto.builder().build();
				VwPrEleccionBaseDetalle registroDetalle = deltalleDiputado.get();
				if(!registroDetalle.getCandidato().isEmpty()){
					String nombre = registroDetalle.getCandidato().get(0).getNombres();
					String apellido = registroDetalle.getCandidato().get(0).getApellidoPaterno().concat(" ").concat(registroDetalle.getCandidato().get(0).getApellidoMaterno());
					participante.setNombreCandidato(nombre + " " + apellido);
				}
				participante.setPorcentajeVotosValidos(registroDetalle.getPorcentajeVotosValidos());
				participante.setTotalVotosValidos(registroDetalle.getVotos());
			}
		}
		if(actaCodigoEstado.equals("C") || actaCodigoEstado.equals("H")) {
			return ActaMapaCalorResponseDto.builder()
					.porcentajeActasContabilizadas(registroResumen.getPorcentajeActasContabilizadas())
					.actasContabilizadas(registroResumen.getActasContabilizadas())
					.ambitoGeografico(registroResumen.getAmbitoGeografico())
					.ubigeoNivel01(registroResumen.getUbigeoNivel01())
					.ubigeoNivel02(registroResumen.getUbigeoNivel02())
					.ubigeoNivel03(registroResumen.getUbigeoNivel03())
					.distritoElectoral(registroResumen.getDistritoElectoral())
					.participante(participante)
					.build();
		}
		return null;
	}
	
	@Override
	public List<VistaResumenGeneralDto> obtenerElecciones(FiltroEleccionesDto filtro) {
		String cacheKey = filtro.toString();
		List<VistaResumenGeneralDto> cachedResult = getCachedValue(CACHE_ELECCIONES, cacheKey);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_ELECCIONES, cacheKey);
			cachedResult = null;
		}
		if (cachedResult != null) return cachedResult;

		String lockKey = "lock:" + CACHE_ELECCIONES + ":" + cacheKey;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_ELECCIONES, cacheKey);
			if (cachedResult != null && !cachedResult.isEmpty()) {
				return cachedResult;
			}

		    List<MaeEleccion> lstEleccion = resumenGeneralRepositoryCustom.findEleccionesByProceso(filtro.getIdProceso(), filtro.getActivo());

		    if (lstEleccion.isEmpty()) {
		        return Collections.emptyList();
		    }

		    List<Integer> lstIdEleccion = lstEleccion.stream().map(maeEleccion -> maeEleccion.getId().intValue()).toList();
		    List<VistaResumenGeneralDto> resultados = new ArrayList<>();
		    
		    FiltroActaEleccionDto filtros = FiltroActaEleccionDto.builder()
					.tipoFiltro(filtro.getTipoFiltro())
					.idAmbitoGeografico(filtro.getIdAmbitoGeografico())
					.idUbigeoDepartamento(filtro.getUbigeoNivel01())
					.idUbigeoProvincia(filtro.getUbigeoNivel02())
					.idUbigeoDistrito(filtro.getUbigeoNivel03())
					.build();
			Predicate<FiltroActaEleccionDto> tieneEleccionAndFiltro = data ->data.getTipoFiltro()!= null && !data.getTipoFiltro().isEmpty() && data.getIdEleccion() != null && data.getIdEleccion() != 0;
			Predicate<FiltroActaEleccionDto> tieneAmbito = data -> data.getIdAmbitoGeografico()!=null && data.getIdAmbitoGeografico() != 0;
			Predicate<FiltroActaEleccionDto> tieneUbigeo1 = data -> data.getIdUbigeoDepartamento()!= null && data.getIdUbigeoDepartamento() != 0;
			Predicate<FiltroActaEleccionDto> tieneUbigeo2 = data -> data.getIdUbigeoProvincia()!= null && data.getIdUbigeoProvincia() != 0;
			Predicate<FiltroActaEleccionDto> tieneUbigeo3 = data -> data.getIdUbigeoDistrito()!= null && data.getIdUbigeoDistrito() != 0;

		    if (lstIdEleccion.contains(Integer.parseInt(TipoEleccionEnum.PRESIDENCIAL.getCodigo().toString()))) {
		        filtros.setIdEleccion(Integer.parseInt(TipoEleccionEnum.PRESIDENCIAL.getCodigo().toString()));
		        resultados.addAll(procesarResultados(
		            lstEleccion,
		            this.obtenerResumenPresidencial(tieneEleccionAndFiltro,tieneAmbito,tieneUbigeo1,tieneUbigeo2,tieneUbigeo3,filtros)
		        ));
		    }

		    if (!resultados.isEmpty()) {
		    	putInCache(CACHE_ELECCIONES, cacheKey, resultados);
		    }
		    return resultados;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private <T extends VwPrEleccionBase> List<VistaResumenGeneralDto> procesarResultados(
	    List<MaeEleccion> lstEleccion,
	    List<T> elecciones
	) {
	    if (elecciones.isEmpty()) {
	        return Collections.emptyList();
	    }

	    return elecciones.stream()
	        .map(vwPrEleccion -> {
	            Optional<MaeEleccion> eleccion = lstEleccion.stream()
	                .filter(e -> e.getId().equals(vwPrEleccion.getTipoEleccion().longValue()))
	                .findFirst();

	            if (eleccion.isEmpty()) {
	                return null; // Manejo de posibles casos nulos
	            }

				Aggregation aggregationModulo = Aggregation.newAggregation(
						Aggregation.match(Criteria.where("n_eleccion").is(eleccion.get().getId())),
						Aggregation.match(Criteria.where("n_activo").is(1)),
						Aggregation.project("_id", "c_nombre")
				);

				MaeModulo maeModulo = primaryMongo.aggregate(
						aggregationModulo,
						"mae_modulo",
						MaeModulo.class
				).getUniqueMappedResult();

				String nombreEleccion = Optional.ofNullable(maeModulo)
						.map(MaeModulo::getNombre)
						.orElse(eleccion.get().getNombre());

	            VistaResumenGeneralDto dto = new VistaResumenGeneralDto();
	            dto.setId(Long.parseLong(eleccion.get().getCodigo()));
	            dto.setNombre(nombreEleccion);
	            dto.setActasContabilizadas(vwPrEleccion.getActasContabilizadas());
	            dto.setPorcentajeActasContabilizadas(vwPrEleccion.getPorcentajeActasContabilizadas());
	            dto.setActasObservadasEnviadas(vwPrEleccion.getActasObservadasEnviadas());
	            dto.setPorcentajeActasObservadasEnviadas(vwPrEleccion.getPorcentajeActasObservadasEnviadas());
	            dto.setActasPendientes(vwPrEleccion.getActasPendientes());
	            dto.setPorcentajeActasPendientes(vwPrEleccion.getPorcentajeActasPendientes());
	            return dto;
	        })
	        .filter(Objects::nonNull)
	        .toList();
	}

	private String obtenerTipoFiltro(String tipoFiltro)  {

		return switch (tipoFiltro) {
			case "total" -> "eleccion";
			case "eleccion" -> "ambito_geografico";
			case "ambito_geografico" -> "ubigeo_nivel_01";
			case "ubigeo_nivel_01" -> "ubigeo_nivel_02";
			case "ubigeo_nivel_02", "ubigeo_nivel_03" -> "ubigeo_nivel_03";
            case DISTRITO_ELECTORAL -> DISTRITO_ELECTORAL;
			default -> "";
		};
	}

	@SuppressWarnings("unchecked")
	private <T> T getCachedValue(String cacheName, Object key) {
		Cache cache = cacheManager.getCache(cacheName);
		if (cache == null) return null;
		Cache.ValueWrapper wrapper = cache.get(key);
		if (wrapper == null) return null;
		return (T) wrapper.get();
	}

	private <T> void putInCache(String cacheName, Object key, T value) {
		Cache cache = cacheManager.getCache(cacheName);
		if (cache != null) {
			cache.put(key, value);
		}
	}

	private void evictCache(String cacheName, Object key) {
		Cache cache = cacheManager.getCache(cacheName);
		if (cache != null) {
			cache.evict(key);
		}
	}
	
}
 