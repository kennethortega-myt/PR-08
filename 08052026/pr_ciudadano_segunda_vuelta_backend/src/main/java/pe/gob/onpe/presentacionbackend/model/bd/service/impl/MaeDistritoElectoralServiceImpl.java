package pe.gob.onpe.presentacionbackend.model.bd.service.impl;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import pe.gob.onpe.presentacionbackend.model.bd.documents.MaeDistritoElectoral;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeDistritoElectoralRepository;
import pe.gob.onpe.presentacionbackend.model.bd.service.MaeDistritoElectoralService;
import pe.gob.onpe.presentacionbackend.model.dto.distritoelectoral.DistritosResponseDto;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MaeDistritoElectoralServiceImpl implements MaeDistritoElectoralService {

	private static final String CACHE_DISTRITO_ELECTORAL_ALL = "distrito_electoral_all_cache";

	private final MaeDistritoElectoralRepository distritoElectoralRepository;
	private final CacheManager cacheManager;
	private final RedissonClient redissonClient;

	@Override
	public void save(MaeDistritoElectoral k) {
		this.distritoElectoralRepository.save(k);
	}

	@Override
	public void saveAll(List<MaeDistritoElectoral> k) {
		this.distritoElectoralRepository.saveAll(k);
	}

	@Override
	public void deleteAll() {
		this.distritoElectoralRepository.deleteAll();
	}

	@Override
	public List<MaeDistritoElectoral> findAll() {
		return this.distritoElectoralRepository.findAll();
	}

	@Override
	public List<DistritosResponseDto> listarDistritos() {
		List<DistritosResponseDto> cached = getCachedValue(CACHE_DISTRITO_ELECTORAL_ALL, "all");
		if (cached != null) return cached;

		String lockKey = "lock:" + CACHE_DISTRITO_ELECTORAL_ALL + ":all";
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_DISTRITO_ELECTORAL_ALL, "all");
			if (cached != null) return cached;

			List<MaeDistritoElectoral> lstMaeDistritoElectoral = this.distritoElectoralRepository.findAll();
			List<DistritosResponseDto> result = lstMaeDistritoElectoral.stream()
					.filter(data -> data.getId()!=0)
					.map(maeDistritoElectoral-> DistritosResponseDto.builder()
							.codigo(maeDistritoElectoral.getId())
							.nombre(maeDistritoElectoral.getNombre())
							.build())
					.toList();
			if (!result.isEmpty()) putInCache(CACHE_DISTRITO_ELECTORAL_ALL, "all", result);
			return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Collections.emptyList();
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
