package pe.gob.onpe.consultaopbackend.model.bd.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabArchivo;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabCronReporteActas;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabReporte;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabReporteAutomatico;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.ActaRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.TabArchivoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.secondary.TabReporteActasRepository;
import pe.gob.onpe.consultaopbackend.model.bd.service.ValidarPorcentajeService;
import pe.gob.onpe.consultaopbackend.model.dto.actas.TramaScePuestaCeroDto;
import pe.gob.onpe.consultaopbackend.s3.S3Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Tests para {@link ProcesamientoActasServiceImpl#eliminarCarpetaDescargaActas()}.
 * Cubre los paths sincrónicos: carpeta existe (200), no existe (404).
 * El bloque async (CompletableFuture.runAsync) no se asserta — el test solo
 * verifica que el método retorna inmediatamente sin esperar el background.
 */
@ExtendWith(MockitoExtension.class)
class ProcesamientoActasServiceImplEliminarCarpetaTest {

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
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", tempDir.toString());
        ReflectionTestUtils.setField(service, "COP_PATH_FILES", "");
    }

    @Test
    void eliminarCarpeta_carpetaExiste_retornaOkYDropeaColecciones() throws IOException {
        // tempDir ya existe (es la carpeta a "limpiar")
        Files.writeString(tempDir.resolve("dummy.txt"), "data");

        ResponseEntity<TramaScePuestaCeroDto> response = service.eliminarCarpetaDescargaActas();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isLimpiarCarpetaDescargaActas()).isTrue();
        // Las colecciones secundarias se eliminan
        verify(secondaryMongoTemplate).dropCollection(TabArchivo.class);
        verify(secondaryMongoTemplate).dropCollection(TabReporteAutomatico.class);
        verify(secondaryMongoTemplate).dropCollection(TabReporte.class);
        verify(secondaryMongoTemplate).dropCollection(TabCronReporteActas.class);
        // La carpeta original se recreó vacía
        assertThat(Files.exists(tempDir)).isTrue();
    }

    @Test
    void eliminarCarpeta_carpetaNoExiste_retorna404YNoDropea() {
        ReflectionTestUtils.setField(service, "COP_NFS_PATH", tempDir.resolve("inexistente").toString());

        ResponseEntity<TramaScePuestaCeroDto> response = service.eliminarCarpetaDescargaActas();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isLimpiarCarpetaDescargaActas()).isFalse();
        assertThat(response.getBody().getMensaje()).contains("La carpeta no existe");
        verify(secondaryMongoTemplate, never()).dropCollection(TabArchivo.class);
    }

    @Test
    void eliminarCarpeta_carpetaVacia_retornaOkYRecreaCarpeta() throws IOException {
        // tempDir vacío — el move funciona, no hay archivos para eliminar
        ResponseEntity<TramaScePuestaCeroDto> response = service.eliminarCarpetaDescargaActas();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(secondaryMongoTemplate, atLeastOnce()).dropCollection(TabArchivo.class);
        assertThat(Files.exists(tempDir)).isTrue();
    }
}
