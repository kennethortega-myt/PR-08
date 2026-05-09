package pe.gob.onpe.consultaopbackend.model.bd.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.ActaRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.TabArchivoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.secondary.TabReporteActasRepository;
import pe.gob.onpe.consultaopbackend.model.bd.service.ValidarPorcentajeService;
import pe.gob.onpe.consultaopbackend.model.dto.reportecron.ArchivoProcesamientoDto;
import pe.gob.onpe.consultaopbackend.s3.S3Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Smoke test para {@link ProcesamientoActasServiceImpl#generarZipsPorRegion}.
 * Cubre el happy path con un par de archivos en una región. El método es privado
 * y se invoca vía ReflectionTestUtils.
 */
@ExtendWith(MockitoExtension.class)
class ProcesamientoActasServiceImplGenerarZipsTest {

    @Mock private TabReporteActasRepository tabProgramacionReporteRepository;
    @Mock private TabArchivoRepository tabArchivoRepository;
    @Mock private ActaRepository vwPrActaRepository;
    @Mock private ValidarPorcentajeService validarPorcentajeService;
    @Mock private ValidacionCronServiceImpl validacionCronService;
    @Mock private S3Service s3Service;
    @Mock private MongoTemplate secondaryMongoTemplate;

    @InjectMocks
    private ProcesamientoActasServiceImpl service;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "despliegueNube", "false");
        ReflectionTestUtils.setField(service, "RUTA_BASE_DESTINO", "");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", tempDir.toString());
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "");
    }

    @SuppressWarnings("unchecked")
    @Test
    void generarZipsPorRegion_unaRegionConArchivos_creaZip() throws IOException {
        // Estructura: tempDir/Presidencial/Lima/ActasyResoluciones/{a.txt,b.txt}
        Path actasyResoluciones = tempDir.resolve("Presidencial").resolve("Lima").resolve("ActasyResoluciones");
        Files.createDirectories(actasyResoluciones);
        Files.writeString(actasyResoluciones.resolve("a.txt"), "contenido-a");
        Files.writeString(actasyResoluciones.resolve("b.txt"), "contenido-b");

        Map<String, List<ArchivoProcesamientoDto>> archivosPorRegion = Map.of("Lima", List.of());

        Map<String, String> result = (Map<String, String>) ReflectionTestUtils.invokeMethod(
                service, "generarZipsPorRegion", archivosPorRegion, 10L, tempDir);

        assertThat(result).containsKey("Lima");
        Path zipGenerado = tempDir.resolve("Presidencial").resolve("Lima").resolve("Presidencial_Lima.zip");
        assertThat(Files.exists(zipGenerado)).isTrue();
        // No se sube a S3 en modo NFS
        verify(s3Service, never()).subirArchivoBucketReporte(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void generarZipsPorRegion_carpetaActasNoExiste_omiteRegion() {
        Path lima = tempDir.resolve("Presidencial").resolve("Lima");
        try {
            Files.createDirectories(lima);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        // No creamos ActasyResoluciones

        Map<String, List<ArchivoProcesamientoDto>> archivosPorRegion = Map.of("Lima", List.of());

        @SuppressWarnings("unchecked")
        Map<String, String> result = (Map<String, String>) ReflectionTestUtils.invokeMethod(
                service, "generarZipsPorRegion", archivosPorRegion, 10L, tempDir);

        // El método crea el ZIP vacío en rutaZip antes de chequear ActasyResoluciones,
        // pero hace continue antes de poner la región en el resultado
        assertThat(result).doesNotContainKey("Lima");
    }
}
