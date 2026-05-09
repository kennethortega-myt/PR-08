package pe.gob.onpe.presentacionbackend.model.bd.service.impl;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import pe.gob.onpe.presentacionbackend.model.bd.documents.DetCatalogoEstructura;
import pe.gob.onpe.presentacionbackend.model.bd.documents.MaeEleccion;
import pe.gob.onpe.presentacionbackend.model.bd.documents.MaeProcesoElectoral;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.DetCatalogoEstructuraRepositoryCustom;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeEleccionRepository;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeProcesoElectoralRepository;
import pe.gob.onpe.presentacionbackend.model.bd.repository.primary.MaeProcesoElectoralRepositoryCustom;
import pe.gob.onpe.presentacionbackend.model.bd.service.MaeProcesoElectoralService;
import pe.gob.onpe.presentacionbackend.model.dto.ProcesoAmbitoDto;
import pe.gob.onpe.presentacionbackend.model.dto.response.ProcesoElectoralActivoResponse;
import pe.gob.onpe.presentacionbackend.utils.ConstantesCatalogo;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class MaeProcesoElectoralServiceImpl implements MaeProcesoElectoralService {

    private static final String CACHE_PROCESO_ACTIVO = "proceso_electoral_activo_cache";
    private static final String CACHE_TIPO_AMBITO = "proceso_electoral_tipo_ambito_cache";
    private static final String CACHE_TIPO_AMBITO_ID = "proceso_electoral_tipo_ambito_id_cache";

    private final MaeProcesoElectoralRepository maeProcesoElectoralRepository;
    private final MaeProcesoElectoralRepositoryCustom maeProcesoElectoralRepositoryCustom;
    private final DetCatalogoEstructuraRepositoryCustom detCatalogoEstructuraRepositoryCustom;
	private final MaeEleccionRepository maeEleccionRepository;
    private final CacheManager cacheManager;
    private final RedissonClient redissonClient;

    @Override
    public void save(MaeProcesoElectoral k) {
        this.maeProcesoElectoralRepository.save(k);
    }

    @Override
    public void saveAll(List<MaeProcesoElectoral> k) {
        this.maeProcesoElectoralRepository.saveAll(k);
    }

    public List<MaeProcesoElectoral> findAll() {
        return this.maeProcesoElectoralRepository.findAll();
    }

    @Override
    public ProcesoElectoralActivoResponse findByActivo() {
		ProcesoElectoralActivoResponse cached = getCachedValue(CACHE_PROCESO_ACTIVO, "all");
		if (cached != null) return cached;

		String lockKey = "lock:" + CACHE_PROCESO_ACTIVO + ":all";
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_PROCESO_ACTIVO, "all");
			if (cached != null) return cached;

			MaeProcesoElectoral model = this.maeProcesoElectoralRepository.findByActivo(1);
			ProcesoElectoralActivoResponse response = null;
			if(model!=null) {
				Optional<MaeEleccion> eleccionPrincipal = maeEleccionRepository.findByProcesoElectoralAndPrincipalAndActivo(model,1,1);

				response = new ProcesoElectoralActivoResponse();
				response.setId(model.getId());
				response.setNombre(model.getNombre());
				response.setAcronimo(model.getAcronimo());
				response.setFechaProceso(model.getFechaConvocatoria());
				response.setTipoProcesoElectoral(model.getTipoProcesoElectoral());

				if (eleccionPrincipal.isPresent()) {
					response.setIdEleccionPrincipal(Integer.parseInt(eleccionPrincipal.get().getCodigo()));
				}

			}
			if (response != null) putInCache(CACHE_PROCESO_ACTIVO, "all", response);
	        return response;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
    }

    @Override
    public void deleteAll() {
        this.maeProcesoElectoralRepository.deleteAll();
    }
    
    @Override
    public ProcesoAmbitoDto getTipoAmbito(String acronimo) {
    	ProcesoAmbitoDto cached = getCachedValue(CACHE_TIPO_AMBITO, acronimo);
    	if (cached != null) return cached;

		String lockKey = "lock:" + CACHE_TIPO_AMBITO + ":" + acronimo;
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_TIPO_AMBITO, acronimo);
			if (cached != null) return cached;

	    	ProcesoAmbitoDto procesoAmb = new ProcesoAmbitoDto();
	    	MaeProcesoElectoral proceso = this.maeProcesoElectoralRepositoryCustom.getProcesoPorAcronimo(acronimo);

			Long idAmbitoElectoral = 0L;
			if(proceso != null) {
				procesoAmb.setIdProceso(proceso.getId());
				procesoAmb.setNombreProceso(proceso.getNombre());
				idAmbitoElectoral = proceso.getTipoAmbitoElectoral();
			}

	    	Long idTablaCatalogo = ConstantesCatalogo.ID_TABLA_MAE_PROCESO_ELECTORAL;
	    	String columna = ConstantesCatalogo.C_COLUMNA_TIPO_AMBITO_ELECTORAL;
	    	
	    	DetCatalogoEstructura estructura = this.detCatalogoEstructuraRepositoryCustom.getDetCatalogoEstructura(idTablaCatalogo, columna, idAmbitoElectoral);
	    	
	    	if(estructura!=null) {
	    		procesoAmb.setIdTipoAmbito(estructura.getCodigo());
	    		procesoAmb.setNombreTipoAmbito(estructura.getScodigo());
	    	}
	    	
	    	if (procesoAmb.getIdProceso() != null) putInCache(CACHE_TIPO_AMBITO, acronimo, procesoAmb);
	    	return procesoAmb;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		} finally {
			if (lock.isHeldByCurrentThread()) lock.unlock();
		}
    }
    
    @Override
    public ProcesoAmbitoDto getTipoAmbitoPorIdProceso(Long idProceso) {
    	ProcesoAmbitoDto cached = getCachedValue(CACHE_TIPO_AMBITO_ID, idProceso);
    	if (cached != null) return cached;

		String lockKey = "lock:" + CACHE_TIPO_AMBITO_ID + ":" + idProceso.toString();
		RLock lock = redissonClient.getLock(lockKey);
		try {
			lock.tryLock(10, 30, TimeUnit.SECONDS);

			cached = getCachedValue(CACHE_TIPO_AMBITO_ID, idProceso);
			if (cached != null) return cached;

	    	ProcesoAmbitoDto procesoAmb = null;
	    	Optional<MaeProcesoElectoral> procesoOp = this.maeProcesoElectoralRepository.findById(idProceso);
	    	
	    	if(procesoOp.isPresent()) {
	    		
	    		procesoAmb = new ProcesoAmbitoDto();
	    		MaeProcesoElectoral proceso = procesoOp.get();
	    		Long idTipoAmbitoElectoral = proceso.getTipoAmbitoElectoral();
	        	Long idTablaCatalogo = ConstantesCatalogo.ID_TABLA_MAE_PROCESO_ELECTORAL;
	        	String columna = ConstantesCatalogo.C_COLUMNA_TIPO_AMBITO_ELECTORAL;
	        	
	        	DetCatalogoEstructura estructura = this.detCatalogoEstructuraRepositoryCustom.getDetCatalogoEstructura(idTablaCatalogo, columna, idTipoAmbitoElectoral);
	        	

				procesoAmb.setIdProceso(proceso.getId());
				procesoAmb.setNombreProceso(proceso.getNombre());

	        	
	        	if(estructura!=null) {
	        		procesoAmb.setIdTipoAmbito(estructura.getCodigo());
	        		procesoAmb.setNombreTipoAmbito(estructura.getScodigo());
	        	}
	    	}
	    	
	    	if (procesoAmb != null) putInCache(CACHE_TIPO_AMBITO_ID, idProceso, procesoAmb);
	    	return procesoAmb;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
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
