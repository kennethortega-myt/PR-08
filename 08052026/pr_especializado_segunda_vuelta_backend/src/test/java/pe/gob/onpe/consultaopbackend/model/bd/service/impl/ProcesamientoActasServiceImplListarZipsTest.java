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
import pe.gob.onpe.consultaopbackend.s3.S3Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Tests para {@link ProcesamientoActasServiceImpl#listarZipsDisponibles(String)}.
 * Cubre las dos ramas (NFS local y S3 nube) controladas por la propiedad despliegue-nube.
 */
@ExtendWith(MockitoExtension.class)
class ProcesamientoActasServiceImplListarZipsTest {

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
    void setUpDefaults() {
        // Configura los @Value fields. Por defecto modo NFS apuntando al @TempDir.
        ReflectionTestUtils.setField(service, "despliegueNube", "false");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", tempDir.toString());
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "");
        ReflectionTestUtils.setField(service, "RUTA_BASE_DESTINO", "");
    }

    private Path crearZip(String tipoEleccion, String region) throws IOException {
        Path subdir = tempDir.resolve(tipoEleccion).resolve(region);
        Files.createDirectories(subdir);
        Path zip = subdir.resolve(tipoEleccion + "_" + region + ".zip");
        Files.writeString(zip, "fake-zip-content");
        return zip;
    }

    // ===== NFS path =====

    @Test
    void nfs_directorioBaseNoExiste_retornaMapVacio() {
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", tempDir.toString() + "/inexistente");

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).isEmpty();
    }

    @Test
    void nfs_directorioBaseSinSubdirectorios_retornaMapVacio() {
        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);
        assertThat(result).isEmpty();
    }

    @Test
    void nfs_tipoEleccionConRegionYZip_retornaEntrada() throws IOException {
        crearZip("Presidencial", "Lima");

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).containsOnlyKeys("Presidencial");
        assertThat(result.get("Presidencial")).hasSize(1);
        Map<String, String> info = result.get("Presidencial").get(0);
        assertThat(info)
                .containsEntry("tipoEleccion", "Presidencial")
                .containsEntry("region", "Lima")
                .containsEntry("nombreArchivo", "Presidencial_Lima.zip")
                .containsEntry("urlDescarga", "/procesamientoActas/descargarZip?tipoEleccion=Presidencial&region=Lima");
        assertThat(info).containsKey("ruta").containsKey("tamanio").containsKey("fechaModificacion");
    }

    @Test
    void nfs_filtroTipoEleccionCoincide_retornaSoloEseTipo() throws IOException {
        crearZip("Presidencial", "Lima");
        crearZip("Diputados", "Cusco");

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles("Presidencial");

        assertThat(result).containsOnlyKeys("Presidencial");
    }

    @Test
    void nfs_filtroTipoEleccionCaseInsensitive() throws IOException {
        crearZip("Presidencial", "Lima");

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles("PRESIDENCIAL");

        assertThat(result).containsOnlyKeys("Presidencial");
    }

    @Test
    void nfs_filtroNoCoincide_retornaVacio() throws IOException {
        crearZip("Presidencial", "Lima");

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles("NoExiste");

        assertThat(result).isEmpty();
    }

    @Test
    void nfs_tipoEleccionSinSubdirectoriosDeRegion_omiteEseTipo() throws IOException {
        Files.createDirectories(tempDir.resolve("Presidencial"));

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).isEmpty();
    }

    @Test
    void nfs_regionSinZipEsperado_seOmite() throws IOException {
        Files.createDirectories(tempDir.resolve("Presidencial").resolve("Lima"));
        // Sin el archivo Presidencial_Lima.zip
        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).isEmpty();
    }

    @Test
    void nfs_multiplesRegionesYTipos_armaEstructuraCompleta() throws IOException {
        crearZip("Presidencial", "Lima");
        crearZip("Presidencial", "Arequipa");
        crearZip("Diputados", "Cusco");

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).containsOnlyKeys("Presidencial", "Diputados");
        assertThat(result.get("Presidencial")).hasSize(2);
        assertThat(result.get("Diputados")).hasSize(1);
    }

    // ===== S3 path =====

    @Test
    void s3_listaConZipValido_retornaEntrada() {
        ReflectionTestUtils.setField(service, "despliegueNube", "true");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", "data");
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "/files");
        when(s3Service.listarObjetosBucketReporte()).thenReturn(
                List.of("data/files/Presidencial/Lima/Presidencial_Lima.zip"));
        lenient().when(s3Service.obtenerTamanioObjeto(anyString())).thenReturn(1024L);
        lenient().when(s3Service.obtenerFechaModificacion(anyString())).thenReturn(new Date());

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).containsOnlyKeys("Presidencial");
        Map<String, String> info = result.get("Presidencial").get(0);
        assertThat(info)
                .containsEntry("tipoEleccion", "Presidencial")
                .containsEntry("region", "Lima")
                .containsEntry("nombreArchivo", "Presidencial_Lima.zip")
                .containsEntry("ruta", "data/files/Presidencial/Lima/Presidencial_Lima.zip");
    }

    @Test
    void s3_keyEnHistoricos_seOmite() {
        ReflectionTestUtils.setField(service, "despliegueNube", "true");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", "data");
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "/files");
        when(s3Service.listarObjetosBucketReporte()).thenReturn(
                List.of("data/files/Presidencial/Lima/historicos/Presidencial_Lima_20260101.zip"));

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).isEmpty();
    }

    @Test
    void s3_keyNoEsZip_seOmite() {
        ReflectionTestUtils.setField(service, "despliegueNube", "true");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", "data");
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "/files");
        when(s3Service.listarObjetosBucketReporte()).thenReturn(
                List.of("data/files/Presidencial/Lima/info.txt"));

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).isEmpty();
    }

    @Test
    void s3_keyConPocosSegmentos_seOmite() {
        ReflectionTestUtils.setField(service, "despliegueNube", "true");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", "data");
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "/files");
        // path relativo "Presidencial/algo.zip" → solo 2 segmentos, debe omitirse
        when(s3Service.listarObjetosBucketReporte()).thenReturn(
                List.of("data/files/Presidencial/algo.zip"));

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).isEmpty();
    }

    @Test
    void s3_filtroTipoEleccion_omiteOtros() {
        ReflectionTestUtils.setField(service, "despliegueNube", "true");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", "data");
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "/files");
        when(s3Service.listarObjetosBucketReporte()).thenReturn(List.of(
                "data/files/Presidencial/Lima/Presidencial_Lima.zip",
                "data/files/Diputados/Cusco/Diputados_Cusco.zip"));
        lenient().when(s3Service.obtenerTamanioObjeto(anyString())).thenReturn(1024L);
        lenient().when(s3Service.obtenerFechaModificacion(anyString())).thenReturn(new Date());

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles("Presidencial");

        assertThat(result).containsOnlyKeys("Presidencial");
    }

    @Test
    void s3_excepcionEnS3Service_seCapturaYRetornaMapVacio() {
        ReflectionTestUtils.setField(service, "despliegueNube", "true");
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", "data");
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "/files");
        when(s3Service.listarObjetosBucketReporte()).thenThrow(new RuntimeException("conexión perdida"));

        Map<String, List<Map<String, String>>> result = service.listarZipsDisponibles(null);

        assertThat(result).isEmpty();
    }
}
