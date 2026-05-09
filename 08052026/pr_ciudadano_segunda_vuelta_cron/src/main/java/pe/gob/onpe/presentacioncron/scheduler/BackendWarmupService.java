package pe.gob.onpe.presentacioncron.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
@RequiredArgsConstructor
public class BackendWarmupService {

    private final RestTemplate restTemplate;

    @Value("${app.backend.base-url}")
    private String baseUrl;

    private static final List<String> ENDPOINTS = List.of(

            // resumen general
            "/proceso/proceso-electoral-activo",
            "/proceso/2/elecciones",
            "/resumen-general/totales?idEleccion=10&tipoFiltro=eleccion",
            "/resumen-general/participantes?idEleccion=10&tipoFiltro=eleccion",
            "/resumen-general/participantes?idEleccion=15&tipoFiltro=eleccion",
            "/resumen-general/participantes?idAmbitoGeografico=1&idEleccion=14&tipoFiltro=distrito_electoral&idDistritoElectoral=15",
            "/resumen-general/totales?idAmbitoGeografico=1&idEleccion=14&tipoFiltro=distrito_electoral&idDistritoElectoral=15",
            "/distrito-electoral/distritos",
            "/resumen-general/totales?idAmbitoGeografico=1&idEleccion=13&tipoFiltro=distrito_electoral&idDistritoElectoral=15",
            "/resumen-general/participantes?idAmbitoGeografico=1&idEleccion=13&tipoFiltro=distrito_electoral&idDistritoElectoral=15",
            "/resumen-general/totales?idEleccion=12&tipoFiltro=eleccion",
            "/resumen-general/participantes?idEleccion=12&tipoFiltro=eleccion",

            // presidenciales
            "/eleccion-presidencial/participantes-ubicacion-geografica-nombre?idEleccion=10&tipoFiltro=eleccion",
            "/mesa/totales?tipoFiltro=eleccion",
            "/resumen-general/mapa-calor?idEleccion=10&tipoFiltro=total",

            // participacion ciudadana
            "/participacion-ciudadana/totales?tipoFiltro=total",
            "/participacion-ciudadana/ubigeos-total?tipoFiltro=total",
            "/participacion-ciudadana/mapa-calor?idEleccion=10&tipoFiltro=total",

            // actas
            "/resumen-general/elecciones?activo=1&idProceso=2&tipoFiltro=eleccion"
    );

    public void warmup() {
        int total = ENDPOINTS.size();
        log.info("[WARMUP] Iniciando warmup de {} endpoints en paralelo...", total);

        long inicio = System.currentTimeMillis();
        AtomicInteger exitosos = new AtomicInteger(0);
        AtomicInteger fallidos = new AtomicInteger(0);

        List<CompletableFuture<Void>> futures = ENDPOINTS.stream()
                .map(endpoint -> CompletableFuture.runAsync(() -> {
                    String url = baseUrl + endpoint;
                    try {
                        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
                        exitosos.incrementAndGet();
                        log.debug("[WARMUP] {} -> HTTP {}", url, response.getStatusCode().value());
                    } catch (Exception e) {
                        fallidos.incrementAndGet();
                        log.error("[WARMUP] Error al llamar '{}': {}", url, e.getMessage());
                    }
                }))
                .toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        long duracion = System.currentTimeMillis() - inicio;
        log.info("[WARMUP] Warmup completado en {} ms. Exitosos: {} | Fallidos: {}",
                duracion, exitosos.get(), fallidos.get());
    }
}
