package pe.gob.onpe.presentacionbackend.model.bd.service.impl;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import pe.gob.onpe.presentacionbackend.model.bd.documents.MaeEleccion;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeEleccionRepository;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeEleccionRepositoryCustom;
import pe.gob.onpe.presentacionbackend.model.bd.service.MaeEleccionService;
import pe.gob.onpe.presentacionbackend.model.dto.response.EleccionesMenuResponse;

import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class MaeEleccionServiceImpl implements MaeEleccionService {

    private static final String CACHE_ELECCION_POR_PROCESO = "eleccion_por_proceso_cache";
    private static final String CACHE_ELECCION_POR_ID = "eleccion_por_id_cache";

    private final MaeEleccionRepository maeEleccionRepository;
    private final MaeEleccionRepositoryCustom maeEleccionRepositoryCustom;
    private final CacheManager cacheManager;
    private final RedissonClient redissonClient;

    @Override
    public void save(MaeEleccion k) {
        this.maeEleccionRepository.save(k);
    }

    @Override
    public void saveAll(List<MaeEleccion> k) {
        this.maeEleccionRepository.saveAll(k);
    }

    @Override
    public void delete(Long idCentroComputo, String proceso) {
        this.maeEleccionRepositoryCustom.deleteByIdCentroComputoAndProceso(idCentroComputo, proceso);
    }

    public List<MaeEleccion> findAll() {
        return this.maeEleccionRepository.findAll();
    }

	@Override
	public List<EleccionesMenuResponse> findEleccionesByProceso(Long idProceso, Integer activo) {
		String cacheKey = idProceso + ":" + activo;
		List<EleccionesMenuResponse> cached = getCachedValue(CACHE_ELECCION_POR_PROCESO, cacheKey);
		if (cached != null) return cached;

		String lockKey = "lock:" + CACHE_ELECCION_POR_PROCESO + ":" + cacheKey;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_ELECCION_POR_PROCESO, cacheKey);
			if (cached != null) return cached;

			List<EleccionesMenuResponse> result = this.maeEleccionRepositoryCustom.findEleccionesByProceso(idProceso, activo);
			if (result != null && !result.isEmpty()) putInCache(CACHE_ELECCION_POR_PROCESO, cacheKey, result);
			return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
	}

	@Override
    public void deleteAll() {
        this.maeEleccionRepository.deleteAll();
    }

	@Override
	public Optional<MaeEleccion> findById(Long id) {
		MaeEleccion cached = getCachedValue(CACHE_ELECCION_POR_ID, id);
		if (cached != null) return Optional.of(cached);

		String lockKey = "lock:" + CACHE_ELECCION_POR_ID + ":" + id.toString();
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_ELECCION_POR_ID, id);
			if (cached != null) return Optional.of(cached);

			Optional<MaeEleccion> result = this.maeEleccionRepository.findById(id);
			if (result.isPresent()) putInCache(CACHE_ELECCION_POR_ID, id, result.get());
			return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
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
