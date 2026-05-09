package pe.gob.onpe.presentacionbackend.model.bd.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import pe.gob.onpe.presentacionbackend.model.bd.documents.MaeUbigeo;
import pe.gob.onpe.presentacionbackend.model.bd.documents.VwPrParticipacionCiudadana;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeUbigeoRepository;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.ParticipacionCiudadanaRepository;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.ParticipacionCiudadanaRepositoryCustom;
import pe.gob.onpe.presentacionbackend.model.bd.service.ParticipacionCiudadanaService;
import pe.gob.onpe.presentacionbackend.model.dto.actas.ActaMapaCalorRequestDto;
import pe.gob.onpe.presentacionbackend.model.dto.actas.ActaMapaCalorResponseDto;
import pe.gob.onpe.presentacionbackend.model.dto.participacionciudadana.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

@Service
@Slf4j
@RequiredArgsConstructor
public class ParticipacionCiudadanaServiceImpl implements ParticipacionCiudadanaService {


	private static final String TOTAL = "total";
	private static final String AMBITO_GEOGRAFICO = "ambito_geografico";
	private static final String UBIGEO_NIVEL_01 = "ubigeo_nivel_01";
	private static final String UBIGEO_NIVEL_02 = "ubigeo_nivel_02";
	private static final String UBIGEO_NIVEL_03 = "ubigeo_nivel_03";
	public static final String LOCAL_VOTACION = "local_votacion";

	private static final String CACHE_XDEP = "participacion_xdep_cache";
	private static final String CACHE_TOTALES = "participacion_totales_cache";
	private static final String CACHE_UBIGEOS = "participacion_ubigeos_cache";
	private static final String CACHE_UBIGEOS_TOTAL = "participacion_ubigeos_total_cache";
	private static final String CACHE_MAPA_CALOR = "participacion_mapa_calor_cache";
	private static final String CACHE_UBIGEOS_REPORTE = "participacion_ubigeos_reporte_cache";

	private final ParticipacionCiudadanaRepository participacionCiudadanaRepository;
	private final ParticipacionCiudadanaRepositoryCustom participacionCiudadanaRepositoryCustom;
	private final MaeUbigeoRepository maeUbigeoRepository;
	private final CacheManager cacheManager;
	private final RedissonClient redissonClient;

	@Override
	public void save(VwPrParticipacionCiudadana k) {
		this.participacionCiudadanaRepository.save(k);
	}

	@Override
	public void saveAll(List<VwPrParticipacionCiudadana> k) {
		this.participacionCiudadanaRepository.saveAll(k);
	}

	@Override
	public void deleteAll() {
		this.participacionCiudadanaRepository.deleteAll();
	}

	@Override
	public List<VwPrParticipacionCiudadana> findAll() {
		return this.participacionCiudadanaRepository.findAll();
	}

	@Override
	public List<ParticipacionCiudadanaResponseDto> obtenerParticipacionCiudadanaXDep(FiltroParticipacionCiudadana filtroParticipacionCiudadana) {
		List<ParticipacionCiudadanaResponseDto> cachedResult = getCachedValue(CACHE_XDEP, filtroParticipacionCiudadana);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_XDEP, filtroParticipacionCiudadana);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		String lockKey = "lock:" + CACHE_XDEP + ":" + filtroParticipacionCiudadana;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_XDEP, filtroParticipacionCiudadana);
			if (cachedResult != null && !cachedResult.isEmpty()) {
				return cachedResult;
			}
			List<ParticipacionCiudadanaResponseDto> result = this.participacionCiudadanaRepositoryCustom.obtenerParticipacionCiudadanaXDep(filtroParticipacionCiudadana);
			if (!result.isEmpty()) {
				putInCache(CACHE_XDEP, filtroParticipacionCiudadana, result);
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
	public Optional<ParticipacionTotalesResponseDto> obtenerTotales(FiltroParticipacionDto filtros) {
		ParticipacionTotalesResponseDto cachedResult = getCachedValue(CACHE_TOTALES, filtros);
		if (cachedResult != null) {
			return Optional.of(cachedResult);
		}

		String lockKey = "lock:" + CACHE_TOTALES + ":" + filtros;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_TOTALES, filtros);
			if (cachedResult != null) {
				return Optional.of(cachedResult);
			}

			Predicate<FiltroParticipacionDto> tienefiltro = data -> data.getTipoFiltro() != null && !data.getTipoFiltro().isEmpty();
			Predicate<FiltroParticipacionDto> tieneAmbito = data -> data.getIdAmbitoGeografico() != null && data.getIdAmbitoGeografico() != 0;
			Predicate<FiltroParticipacionDto> tieneUbigeo1 = data -> data.getUbigeoNivel01() != null && data.getUbigeoNivel01() != 0;
			Predicate<FiltroParticipacionDto> tieneUbigeo2 = data -> data.getUbigeoNivel02() != null && data.getUbigeoNivel02() != 0;
			Predicate<FiltroParticipacionDto> tieneUbigeo3 = data -> data.getUbigeoNivel03() != null && data.getUbigeoNivel03() != 0;
			Predicate<FiltroParticipacionDto> tieneLocalVotacion = data -> data.getIdLocalVotacion() != null && data.getIdLocalVotacion().compareTo(0L) != 0;

			Optional<ParticipacionTotalesResponseDto> result;

			if(tienefiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).and(tieneLocalVotacion.negate()).test(filtros)){
				result = participacionCiudadanaRepository.findByTipoFiltro(filtros.getTipoFiltro())
						.stream()
						.findAny()
						.map(ParticipacionCiudadanaServiceImpl::mapperTotales);
			} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).and(tieneLocalVotacion.negate()).test(filtros)){

				result = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeografico(filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico())
						.stream()
						.findAny()
						.map(ParticipacionCiudadanaServiceImpl::mapperTotales);
			} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).and(tieneLocalVotacion.negate()).test(filtros)){
				result = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01())
						.stream()
						.findAny()
						.map(ParticipacionCiudadanaServiceImpl::mapperTotales);
			} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).and(tieneLocalVotacion.negate()).test(filtros)){
				result = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02())
						.stream()
						.findAny()
						.map(ParticipacionCiudadanaServiceImpl::mapperTotales);
			} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).and(tieneLocalVotacion.negate()).test(filtros)){
				result = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(),filtros.getUbigeoNivel03())
						.stream()
						.findAny()
						.map(ParticipacionCiudadanaServiceImpl::mapperTotales);
			} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).and(tieneLocalVotacion).test(filtros)){
				result = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03AndIdLocalVotacion(filtros.getTipoFiltro(),filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(),filtros.getUbigeoNivel03(),filtros.getIdLocalVotacion())
						.stream()
						.findAny()
						.map(ParticipacionCiudadanaServiceImpl::mapperTotales);
			} else {
				log.info("servicio de participación ciudadana - obtenerTotales - request no mapeado:  " + filtros);
				result = Optional.empty();
			}
			if (result.isPresent()) {
				putInCache(CACHE_TOTALES, filtros, result.get());
			}
			return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	@Override
	public Optional<ParticipacionDetalleResponseDto> listarUbigeos(FiltroParticipacionDto filtros, int pagina, int tamanio) {
		String cacheKey = filtros.toString() + ":" + pagina + ":" + tamanio;
		ParticipacionDetalleResponseDto cachedResult = getCachedValue(CACHE_UBIGEOS, cacheKey);
		if (cachedResult != null) {
			return Optional.of(cachedResult);
		}

		String lockKey = "lock:" + CACHE_UBIGEOS + ":" + cacheKey;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_UBIGEOS, cacheKey);
			if (cachedResult != null) {
				return Optional.of(cachedResult);
			}

		Predicate<FiltroParticipacionDto> tienefiltroLu = data ->	data.getTipoFiltro() != null && !data.getTipoFiltro().isEmpty();
		Predicate<FiltroParticipacionDto> tieneAmbitoLu = data -> data.getIdAmbitoGeografico()!= null && data.getIdAmbitoGeografico() != 0;
		Predicate<FiltroParticipacionDto> tieneUbigeo1Lu = data -> data.getUbigeoNivel01()!= null && data.getUbigeoNivel01() != 0;
		Predicate<FiltroParticipacionDto> tieneUbigeo2Lu = data -> data.getUbigeoNivel02()!= null && data.getUbigeoNivel02() != 0;
		Predicate<FiltroParticipacionDto> tieneUbigeo3Lu = data -> data.getUbigeoNivel03()!= null && data.getUbigeoNivel03() != 0;

		String tipoFiltroLu = switch (filtros.getTipoFiltro()) {
			case TOTAL -> AMBITO_GEOGRAFICO;
            case AMBITO_GEOGRAFICO -> UBIGEO_NIVEL_01;
            case UBIGEO_NIVEL_01 -> UBIGEO_NIVEL_02;
            case UBIGEO_NIVEL_02 -> UBIGEO_NIVEL_03;
            case UBIGEO_NIVEL_03 -> LOCAL_VOTACION;
            default -> "";
        };

		Pageable paginacion = PageRequest.of(pagina,tamanio);
		Page<VwPrParticipacionCiudadana> registros = null;
		Optional<ParticipacionDetalleResponseDto> result;

		if(tienefiltroLu.and(tieneAmbitoLu.negate()).and(tieneUbigeo1Lu.negate()).and(tieneUbigeo2Lu.negate()).and(tieneUbigeo3Lu.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltro(tipoFiltroLu,paginacion);
			result = construirRespuesta(registros);
		} else if(tienefiltroLu.and(tieneAmbitoLu).and(tieneUbigeo1Lu.negate()).and(tieneUbigeo2Lu.negate()).and(tieneUbigeo3Lu.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeografico(tipoFiltroLu,filtros.getIdAmbitoGeografico(),paginacion);
			result = construirRespuesta(registros);
		} else if(tienefiltroLu.and(tieneAmbitoLu).and(tieneUbigeo1Lu).and(tieneUbigeo2Lu.negate()).and(tieneUbigeo3Lu.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(tipoFiltroLu,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),paginacion);
			result = construirRespuesta(registros);
		} else if(tienefiltroLu.and(tieneAmbitoLu).and(tieneUbigeo1Lu).and(tieneUbigeo2Lu).and(tieneUbigeo3Lu.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(tipoFiltroLu,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(), paginacion);
			result = construirRespuesta(registros);
		} else if(tienefiltroLu.and(tieneAmbitoLu).and(tieneUbigeo1Lu).and(tieneUbigeo2Lu).and(tieneUbigeo3Lu).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(tipoFiltroLu,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(),filtros.getUbigeoNivel03(), paginacion);
			result = construirRespuesta(registros);
		} else {
			log.info("servicio de participación ciudadana - listarUbigeos - request no mapeado:  " + filtros);
			result = Optional.empty();
		}
		if (result.isPresent()) {
			putInCache(CACHE_UBIGEOS, cacheKey, result.get());
		}
		return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private Optional<ParticipacionDetalleResponseDto> construirRespuesta(Page<VwPrParticipacionCiudadana> registros){

		List<ParticipacionUbigeosResponseDto> ubigeos = registros.getContent().stream()
				.map(ParticipacionCiudadanaServiceImpl::mapperUbigeos)
				.toList();

		return Optional.of(ParticipacionDetalleResponseDto.builder()
				.ubigeos(ubigeos)
				.paginaActual(registros.getNumber())
				.totalPaginas(registros.getTotalPages())
				.totalRegistros(registros.getTotalElements())
				.build());
	}

	private static ParticipacionTotalesResponseDto mapperTotales(VwPrParticipacionCiudadana registroUnico){

		return ParticipacionTotalesResponseDto.builder()
				.totalAusentes(registroUnico.getTotalAusentes())
				.totalElectoresHabiles(registroUnico.getTotalElectoresHabiles())
				.totalAsistentes(registroUnico.getTotalAsistentes())
				.porcentajeAsistentes(registroUnico.getPorcentajeAsistentes())
				.porcentajeAusentes(registroUnico.getPorcentajeAusentes())
				.build();
	}

	private static ParticipacionUbigeosResponseDto mapperUbigeos(VwPrParticipacionCiudadana registroUnico){

		return ParticipacionUbigeosResponseDto.builder()
				.porcentajeAsistentes(registroUnico.getPorcentajeAsistentes())
				.porcentajeAusentes(registroUnico.getPorcentajeAusentes())
				.ambitoGeografico(registroUnico.getAmbitoGeografico())
				.ubigeoNivel01(registroUnico.getUbigeoNivel01())
				.ubigeoNivel02(registroUnico.getUbigeoNivel02())
				.ubigeoNivel03(registroUnico.getUbigeoNivel03())
				.idLocalVotacion(registroUnico.getIdLocalVotacion())
				.build();
	}

	@Override
	public List<ParticipacionUbigeosResponseDto> listarUbigeosTotal(FiltroParticipacionDto filtros) {
		List<ParticipacionUbigeosResponseDto> cachedResult = getCachedValue(CACHE_UBIGEOS_TOTAL, filtros);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_UBIGEOS_TOTAL, filtros);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		String lockKey = "lock:" + CACHE_UBIGEOS_TOTAL + ":" + filtros;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_UBIGEOS_TOTAL, filtros);
			if (cachedResult != null && !cachedResult.isEmpty()) {
				return cachedResult;
			}

		Predicate<FiltroParticipacionDto> tienefiltro = data ->	data.getTipoFiltro() != null && !data.getTipoFiltro().isEmpty();
		Predicate<FiltroParticipacionDto> tieneAmbito = data -> data.getIdAmbitoGeografico()!= null && data.getIdAmbitoGeografico() != 0;
		Predicate<FiltroParticipacionDto> tieneUbigeo1 = data -> data.getUbigeoNivel01()!= null && data.getUbigeoNivel01() != 0;
		Predicate<FiltroParticipacionDto> tieneUbigeo2 = data -> data.getUbigeoNivel02()!= null && data.getUbigeoNivel02() != 0;
		Predicate<FiltroParticipacionDto> tieneUbigeo3 = data -> data.getUbigeoNivel03()!= null && data.getUbigeoNivel03() != 0;

		String tipoFiltro = switch (filtros.getTipoFiltro()) {
			case TOTAL -> AMBITO_GEOGRAFICO;
			case AMBITO_GEOGRAFICO -> UBIGEO_NIVEL_01;
			case UBIGEO_NIVEL_01 -> UBIGEO_NIVEL_02;
			case UBIGEO_NIVEL_02 -> UBIGEO_NIVEL_03;
			case UBIGEO_NIVEL_03 -> LOCAL_VOTACION;
			default -> "";
		};

		List<ParticipacionUbigeosResponseDto> registros;

		if(tienefiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltro(tipoFiltro)
					.stream().map(ParticipacionCiudadanaServiceImpl::mapperUbigeos)
					.toList();
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeografico(tipoFiltro,filtros.getIdAmbitoGeografico()).stream().map(ParticipacionCiudadanaServiceImpl::mapperUbigeos)
					.toList();
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01()).stream().map(ParticipacionCiudadanaServiceImpl::mapperUbigeos)
					.toList();
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02()).stream().map(ParticipacionCiudadanaServiceImpl::mapperUbigeos)
					.toList();
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(),filtros.getUbigeoNivel03()).stream().map(ParticipacionCiudadanaServiceImpl::mapperUbigeos)
					.toList();
		} else {
			log.info("servicio de participación ciudadana - listarUbigeos total - request no mapeado:  " + filtros);
			registros = Collections.emptyList();
		}
		if (!registros.isEmpty()) {
			putInCache(CACHE_UBIGEOS_TOTAL, filtros, registros);
		}
		return registros;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	@Override
	public List<ActaMapaCalorResponseDto> listarMapaCalor(ActaMapaCalorRequestDto filtros) {
		List<ActaMapaCalorResponseDto> cachedResult = getCachedValue(CACHE_MAPA_CALOR, filtros);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_MAPA_CALOR, filtros);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		String lockKey = "lock:" + CACHE_MAPA_CALOR + ":" + filtros;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_MAPA_CALOR, filtros);
			if (cachedResult != null && !cachedResult.isEmpty()) {
				return cachedResult;
			}

		Predicate<ActaMapaCalorRequestDto> tieneTipoFiltro = data ->
				data.getTipoFiltro()!= null && !data.getTipoFiltro().isEmpty();
		Predicate<ActaMapaCalorRequestDto> tieneAmbito= data -> data.getIdAmbitoGeografico()!=null && data.getIdAmbitoGeografico() != 0;
		Predicate<ActaMapaCalorRequestDto> tieneUbigeo1 = data -> data.getUbigeoNivel01()!= null && data.getUbigeoNivel01() != 0;
		Predicate<ActaMapaCalorRequestDto> tieneUbigeo2 = data -> data.getUbigeoNivel02()!= null && data.getUbigeoNivel02() != 0;
		Predicate<ActaMapaCalorRequestDto> tieneUbigeo3 = data -> data.getUbigeoNivel03()!= null && data.getUbigeoNivel03() != 0;

		String tipoFiltro = obtenerTipoFiltro(filtros.getTipoFiltro());

		List<VwPrParticipacionCiudadana> registros = null;
		List<ActaMapaCalorResponseDto> result;
		if(tieneTipoFiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltro(tipoFiltro);
			result = construirRespuesta(registros);
		} else if(tieneTipoFiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeografico(tipoFiltro,filtros.getIdAmbitoGeografico());
			result = construirRespuesta(registros);
		} else if(tieneTipoFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01());
			result = construirRespuesta(registros);
		} else if(tieneTipoFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02());
			result = construirRespuesta(registros);
		} else if(tieneTipoFiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(),filtros.getUbigeoNivel03());
			result = construirRespuesta(registros);
		} else {
			result = Collections.emptyList();
		}
		if (!result.isEmpty()) {
			putInCache(CACHE_MAPA_CALOR, filtros, result);
		}
		return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private String obtenerTipoFiltro(String tipoFiltro)  {

		return switch (tipoFiltro) {
			case "todos" -> AMBITO_GEOGRAFICO;
			case TOTAL -> TOTAL;
			case AMBITO_GEOGRAFICO -> UBIGEO_NIVEL_01;
			case UBIGEO_NIVEL_01 -> UBIGEO_NIVEL_02;
			case UBIGEO_NIVEL_02 -> UBIGEO_NIVEL_03;
			case UBIGEO_NIVEL_03 -> LOCAL_VOTACION;
			default -> "";
		};
	}

	private List<ActaMapaCalorResponseDto> construirRespuesta(List<VwPrParticipacionCiudadana> registros){

		return  registros.stream()
				.map(ParticipacionCiudadanaServiceImpl::mapperMapaCalor)
				.toList();
	}
	private static ActaMapaCalorResponseDto mapperMapaCalor(VwPrParticipacionCiudadana registro){

		return ActaMapaCalorResponseDto.builder()
				.porcentajeAsistentes(registro.getPorcentajeAsistentes())
				.asistentes(registro.getTotalAsistentes())
				.ambitoGeografico(registro.getAmbitoGeografico())
				.ubigeoNivel01(registro.getUbigeoNivel01())
				.ubigeoNivel02(registro.getUbigeoNivel02())
				.ubigeoNivel03(registro.getUbigeoNivel03())
				.build();

	}
	@Override
	public List<ParticipacionTotalesResponseReporteDto> listarUbigeosReporte(FiltroParticipacionReporteDto filtros) {
		List<ParticipacionTotalesResponseReporteDto> cachedResult = getCachedValue(CACHE_UBIGEOS_REPORTE, filtros);
		if (cachedResult != null && cachedResult.isEmpty()) {
			evictCache(CACHE_UBIGEOS_REPORTE, filtros);
			cachedResult = null;
		}
		if (cachedResult != null) {
			return cachedResult;
		}

		String lockKey = "lock:" + CACHE_UBIGEOS_REPORTE + ":" + filtros;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);
			cachedResult = getCachedValue(CACHE_UBIGEOS_REPORTE, filtros);
			if (cachedResult != null && !cachedResult.isEmpty()) {
				return cachedResult;
			}
		Predicate<FiltroParticipacionReporteDto> tienefiltro = data ->	data.getTipoFiltro() != null && !data.getTipoFiltro().isEmpty();
		Predicate<FiltroParticipacionReporteDto> tieneAmbito = data -> data.getIdAmbitoGeografico()!= null && data.getIdAmbitoGeografico() != 0;
		Predicate<FiltroParticipacionReporteDto> tieneUbigeo1 = data -> data.getUbigeoNivel01()!= null && data.getUbigeoNivel01() != 0;
		Predicate<FiltroParticipacionReporteDto> tieneUbigeo2 = data -> data.getUbigeoNivel02()!= null && data.getUbigeoNivel02() != 0;
		Predicate<FiltroParticipacionReporteDto> tieneUbigeo3 = data -> data.getUbigeoNivel03()!= null && data.getUbigeoNivel03() != 0;

		String tipoFiltro = switch (filtros.getTipoFiltro()) {
			case TOTAL -> AMBITO_GEOGRAFICO;
			case AMBITO_GEOGRAFICO -> UBIGEO_NIVEL_01;
			case UBIGEO_NIVEL_01 -> UBIGEO_NIVEL_02;
			case UBIGEO_NIVEL_02, UBIGEO_NIVEL_03 -> UBIGEO_NIVEL_03;
            default -> "";
		};

		List<VwPrParticipacionCiudadana> registros = null;
		List<ParticipacionTotalesResponseReporteDto> result;

		if(tienefiltro.and(tieneAmbito.negate()).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltro(tipoFiltro);
			result = construirRespuestaReporte(registros,filtros);
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1.negate()).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeografico(tipoFiltro,filtros.getIdAmbitoGeografico());
			result = construirRespuestaReporte(registros,filtros);
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2.negate()).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01());
			result = construirRespuestaReporte(registros,filtros);
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3.negate()).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02());
			result = construirRespuestaReporte(registros,filtros);
		} else if(tienefiltro.and(tieneAmbito).and(tieneUbigeo1).and(tieneUbigeo2).and(tieneUbigeo3).test(filtros)){
			registros = participacionCiudadanaRepository.findByTipoFiltroAndAmbitoGeograficoAndUbigeoNivel01AndUbigeoNivel02AndUbigeoNivel03(tipoFiltro,filtros.getIdAmbitoGeografico(),filtros.getUbigeoNivel01(),filtros.getUbigeoNivel02(),filtros.getUbigeoNivel03());
			result = construirRespuestaReporte(registros,filtros);
		} else {
			log.info("servicio de participación ciudadana - listarUbigeos reporte - request no mapeado:  " + filtros);
			result = Collections.emptyList();
		}
		if (!result.isEmpty()) {
			putInCache(CACHE_UBIGEOS_REPORTE, filtros, result);
		}
		return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	private List<ParticipacionTotalesResponseReporteDto> construirRespuestaReporte(List<VwPrParticipacionCiudadana> registros, FiltroParticipacionReporteDto filtros) {


		List<ParticipacionTotalesResponseReporteDto> listaReporte = registros.stream()
				.map(data -> mapperCamposReporte(data,filtros.getTipoFiltro()))
				.toList();

		if(!filtros.getTipoFiltro().equals(TOTAL)){
			List<Long> idUbigeos = listaReporte.stream().map(ParticipacionTotalesResponseReporteDto::getIdDetalleUbicacion)
					.filter(Objects::nonNull)
					.toList();
			List<MaeUbigeo> ubigeospc;
			if(!idUbigeos.isEmpty()){
				ubigeospc = maeUbigeoRepository.findByIds(idUbigeos);
			} else {
				ubigeospc = null;
			}
			if(ubigeospc!= null){
				listaReporte.forEach(data ->  {
					Optional<MaeUbigeo> ubigeo = ubigeospc.stream()
							.filter(ele -> ele.getId().compareTo(data.getIdDetalleUbicacion())==0).findFirst();
					ubigeo.ifPresent(ubi ->  data.setDetalleUbicacion(ubi.getCNombre()));
				});
			}


		}

		return  listaReporte;
	}

	private static ParticipacionTotalesResponseReporteDto mapperCamposReporte(VwPrParticipacionCiudadana registro, String tipoFiltro){

		Integer idDetalle = 0;
		String detalleUbicacion = null;

		switch (tipoFiltro) {
			case TOTAL -> {
				detalleUbicacion = registro.getAmbitoGeografico().compareTo(1) == 0 ? "PERÚ" : "EXTRANJERO";
				idDetalle = registro.getAmbitoGeografico();
			}
			case AMBITO_GEOGRAFICO -> idDetalle = registro.getUbigeoNivel01();
			case UBIGEO_NIVEL_01 -> idDetalle = registro.getUbigeoNivel02();
			case UBIGEO_NIVEL_02, UBIGEO_NIVEL_03 -> idDetalle = registro.getUbigeoNivel03();
			default -> idDetalle = 0;
        }

		return ParticipacionTotalesResponseReporteDto.builder()
				.idDetalleUbicacion(Long.valueOf(idDetalle))
				.detalleUbicacion(detalleUbicacion)
				.asistentes(registro.getTotalAsistentes())
				.asistentesPorcentaje(registro.getPorcentajeAsistentes())
				.ausentes(registro.getTotalAusentes())
				.ausentesPorcentaje(registro.getPorcentajeAusentes())
				.electoresHabiles(registro.getTotalElectoresHabiles())
				.build();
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
