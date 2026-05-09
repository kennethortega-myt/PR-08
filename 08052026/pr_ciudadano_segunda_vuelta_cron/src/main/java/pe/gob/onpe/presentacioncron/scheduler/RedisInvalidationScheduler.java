package pe.gob.onpe.presentacioncron.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisInvalidationScheduler {

    private final RedisTemplate<String, Object> redisTemplate;
    private final BackendWarmupService backendWarmupService;

    private static final List<String> CACHE_NAMES = List.of(
            // Eleccion presidencial
            "eleccion_presidencial_ubicacion_geografica_cache",
            "eleccion_presidencial_ubicacion_geografica_nombre_cache",
            "eleccion_presidencial_organizacion_politica_cache",
            // Mesa
            "mesa_totales_cache",
            // Resumen
            "resumen_totales_por_eleccion_cache",
            "resumen_participantes_por_eleccion_cache",
            "resumen_mapa_calor_cache",
            // Participacion
            "participacion_xdep_cache",
            "participacion_totales_cache",
            "participacion_ubigeos_cache",
            "participacion_ubigeos_total_cache",
            "participacion_mapa_calor_cache",
            "participacion_ubigeos_reporte_cache",
            // Actas
            "acta_por_id_cache",
            "actas_cache",
            "actas_observadas_cache",
            "acta_mesa_cache",
            // Reporte automatico
            "reporte_automatico_cache",
            // Distrito electoral
            "distrito_electoral_all_cache",
            // Proceso electoral
            "proceso_electoral_activo_cache",
            "proceso_electoral_tipo_ambito_cache",
            "proceso_electoral_tipo_ambito_id_cache",
            // Eleccion
            "eleccion_por_proceso_cache",
            "eleccion_por_id_cache"
    );

    private static final String CACHE_KEY_PREFIX = "pr:";

    /**
     * Ejecuta la invalidacion de todas las keys de cache de presentacion-backend.
     * El cron es configurable via la property: redis.invalidation.cron
     * Valor por defecto: cada 5 minutos (0 0/5 * * * *)
     */
    @Scheduled(cron = "${redis.invalidation.cron:0 0/5 * * * *}", zone = "America/Lima")
    public void invalidarCachesPresentacionBackend() {
        log.info("[CRON] Iniciando invalidacion de caches de presentacion-backend en Redis...");

        int totalKeysEliminadas = 0;
        int cachesConErrores = 0;

        for (String cacheName : CACHE_NAMES) {
            try {
                String patron = CACHE_KEY_PREFIX + cacheName + "::*";
                Set<String> keys = redisTemplate.keys(patron);

                if (keys != null && !keys.isEmpty()) {
                    Long eliminadas = redisTemplate.delete(keys);
                    totalKeysEliminadas += (eliminadas != null ? eliminadas.intValue() : 0);
                    log.debug("[CRON] Cache '{}': {} keys eliminadas", cacheName, eliminadas);
                } else {
                    log.debug("[CRON] Cache '{}': sin keys activas", cacheName);
                }
            } catch (Exception e) {
                cachesConErrores++;
                log.error("[CRON] Error al invalidar cache '{}': {}", cacheName, e.getMessage());
            }
        }

        log.info("[CRON] Invalidacion completada. Keys eliminadas: {} | Caches con error: {}",
                totalKeysEliminadas, cachesConErrores);

        backendWarmupService.warmup();
    }

}
