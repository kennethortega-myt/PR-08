package pe.gob.onpe.consultaopbackend.model.bd.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrDiputados;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrEleccionBaseDetalle;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrParlamentoAndino;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrPresidenciales;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrRevocatoriaDistrital;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrSenadoresDistritoElectoralMultiple;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrSenadoresDistritoNacionalUnico;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.MaeFechaRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.MaeResumenGeneralRepositoryCustom;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrDiputadosRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrParlamentoAndinoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrPresidencialesRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrRevocatoriaDistritalRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrSenadoresDistritoElectoralMultipleRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrSenadoresDistritoNacionalUnicoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.service.ParticipacionCiudadanaService;
import pe.gob.onpe.consultaopbackend.model.dto.resumengeneral.ActaRespuestaReporteDto;
import pe.gob.onpe.consultaopbackend.model.dto.resumengeneral.FiltroActaEleccionReporteDto;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Tests para el método privado obtenerVotosOrgPoliticaParaReporte invocado vía
 * ReflectionTestUtils para no modificar la visibilidad del SUT.
 */
@ExtendWith(MockitoExtension.class)
class ResumenGeneralServiceImplTest {

    private static final String METHOD_NAME = "obtenerVotosOrgPoliticaParaReporte";
    private static final String CODIGO_OP = "OP01";
    private static final String TIPO_FILTRO_ELECCION = "eleccion";
    private static final String TIPO_FILTRO_DISTRITO = "distrito_electoral";

    // idEleccion → TipoEleccionEnum descripcion
    private static final int ID_PRESIDENCIAL = 10;
    private static final int ID_DIPUTADOS = 13;
    private static final int ID_PARLAMENTO_ANDINO = 12;
    private static final int ID_SENADORES_27 = 14;
    private static final int ID_SENADORES_33 = 15;
    private static final int ID_REVOCATORIA = 7;

    @Mock private MaeResumenGeneralRepositoryCustom resumenGeneralRepositoryCustom;
    @Mock private VwPrPresidencialesRepository vwPrPresidencialesRepository;
    @Mock private VwPrDiputadosRepository vwPrDiputadosRepository;
    @Mock private VwPrParlamentoAndinoRepository vwPrParlamentoAndinoRepository;
    @Mock private VwPrSenadoresDistritoElectoralMultipleRepository vwPrSenadoresDistritoElectoralMultipleRepository;
    @Mock private VwPrSenadoresDistritoNacionalUnicoRepository vwPrSenadoresDistritoNacionalUnicoRepository;
    @Mock private MaeFechaRepository maeFechaRepository;
    @Mock private ParticipacionCiudadanaService participacionCiudadanaService;
    @Mock private VwPrRevocatoriaDistritalRepository vwPrRevocatoriaDistritalRepository;

    @InjectMocks
    private ResumenGeneralServiceImpl service;

    private FiltroActaEleccionReporteDto filtros;

    @BeforeEach
    void setUp() {
        filtros = FiltroActaEleccionReporteDto.builder()
                .idEleccion(ID_PRESIDENCIAL)
                .tipoFiltro(TIPO_FILTRO_ELECCION)
                .codigoOp(CODIGO_OP)
                .build();
    }

    @SuppressWarnings("unchecked")
    private Optional<ActaRespuestaReporteDto> invoke(FiltroActaEleccionReporteDto f) {
        return (Optional<ActaRespuestaReporteDto>) ReflectionTestUtils.invokeMethod(
                service, METHOD_NAME, f);
    }

    private VwPrEleccionBaseDetalle detalleConVotos(String codigo, int votos, int estado, int grafico) {
        return VwPrEleccionBaseDetalle.builder()
                .codigo(codigo)
                .votos(votos)
                .estado(estado)
                .grafico(grafico)
                .build();
    }

    @Test
    void presidencial_listaConRegistro_retornaActaRespuestaConVotos() {
        VwPrPresidenciales registro = VwPrPresidenciales.builder()
                .totalActas(100).actasContabilizadas(80).actasObservadasEnviadas(5).actasPendientes(15)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 1234, 1, 1)))
                .build();
        filtros.setIdEleccion(ID_PRESIDENCIAL);
        when(vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(ID_PRESIDENCIAL, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        Optional<ActaRespuestaReporteDto> result = invoke(filtros);

        assertThat(result).isPresent();
        ActaRespuestaReporteDto dto = result.get();
        assertThat(dto.getTotalActas()).isEqualTo(100);
        assertThat(dto.getContabilizadas()).isEqualTo(80);
        assertThat(dto.getEnviadasJee()).isEqualTo(5);
        assertThat(dto.getPendientesJee()).isEqualTo(15);
        assertThat(dto.getVotosOrgPolitica()).isEqualTo(1234);
    }

    @Test
    void presidencial_listaVacia_retornaEmpty() {
        filtros.setIdEleccion(ID_PRESIDENCIAL);
        when(vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(ID_PRESIDENCIAL, TIPO_FILTRO_ELECCION))
                .thenReturn(Collections.emptyList());

        assertThat(invoke(filtros)).isEmpty();
    }

    @Test
    void diputados_listaConRegistro_retornaActaRespuestaConVotos() {
        VwPrDiputados registro = VwPrDiputados.builder()
                .totalActas(50).actasContabilizadas(40).actasObservadasEnviadas(2).actasPendientes(8)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 500, 1, 1)))
                .build();
        filtros.setIdEleccion(ID_DIPUTADOS);
        when(vwPrDiputadosRepository.findByTipoEleccionAndTipoFiltro(ID_DIPUTADOS, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        Optional<ActaRespuestaReporteDto> result = invoke(filtros);

        assertThat(result).isPresent();
        assertThat(result.get().getVotosOrgPolitica()).isEqualTo(500);
        assertThat(result.get().getTotalActas()).isEqualTo(50);
    }

    @Test
    void diputados_listaVacia_retornaEmpty() {
        filtros.setIdEleccion(ID_DIPUTADOS);
        when(vwPrDiputadosRepository.findByTipoEleccionAndTipoFiltro(ID_DIPUTADOS, TIPO_FILTRO_ELECCION))
                .thenReturn(Collections.emptyList());

        assertThat(invoke(filtros)).isEmpty();
    }

    @Test
    void parlamentoAndino_listaConRegistro_retornaActaRespuestaConVotos() {
        VwPrParlamentoAndino registro = VwPrParlamentoAndino.builder()
                .totalActas(20).actasContabilizadas(18).actasObservadasEnviadas(1).actasPendientes(1)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 200, 1, 1)))
                .build();
        filtros.setIdEleccion(ID_PARLAMENTO_ANDINO);
        when(vwPrParlamentoAndinoRepository.findByTipoEleccionAndTipoFiltro(ID_PARLAMENTO_ANDINO, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        Optional<ActaRespuestaReporteDto> result = invoke(filtros);

        assertThat(result).isPresent();
        assertThat(result.get().getVotosOrgPolitica()).isEqualTo(200);
    }

    @Test
    void parlamentoAndino_listaVacia_retornaEmpty() {
        filtros.setIdEleccion(ID_PARLAMENTO_ANDINO);
        when(vwPrParlamentoAndinoRepository.findByTipoEleccionAndTipoFiltro(ID_PARLAMENTO_ANDINO, TIPO_FILTRO_ELECCION))
                .thenReturn(Collections.emptyList());

        assertThat(invoke(filtros)).isEmpty();
    }

    @Test
    void senadores27_listaConRegistro_retornaActaRespuestaConVotos() {
        VwPrSenadoresDistritoElectoralMultiple registro = VwPrSenadoresDistritoElectoralMultiple.builder()
                .totalActas(30).actasContabilizadas(25).actasObservadasEnviadas(2).actasPendientes(3)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 300, 1, 1)))
                .build();
        filtros.setIdEleccion(ID_SENADORES_27);
        when(vwPrSenadoresDistritoElectoralMultipleRepository.findByTipoEleccionAndTipoFiltro(ID_SENADORES_27, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        Optional<ActaRespuestaReporteDto> result = invoke(filtros);

        assertThat(result).isPresent();
        assertThat(result.get().getVotosOrgPolitica()).isEqualTo(300);
    }

    @Test
    void senadores27_listaVacia_retornaEmpty() {
        filtros.setIdEleccion(ID_SENADORES_27);
        when(vwPrSenadoresDistritoElectoralMultipleRepository.findByTipoEleccionAndTipoFiltro(ID_SENADORES_27, TIPO_FILTRO_ELECCION))
                .thenReturn(Collections.emptyList());

        assertThat(invoke(filtros)).isEmpty();
    }

    @Test
    void senadores33_listaConRegistro_retornaActaRespuestaConVotos() {
        VwPrSenadoresDistritoNacionalUnico registro = VwPrSenadoresDistritoNacionalUnico.builder()
                .totalActas(40).actasContabilizadas(35).actasObservadasEnviadas(2).actasPendientes(3)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 400, 1, 1)))
                .build();
        filtros.setIdEleccion(ID_SENADORES_33);
        when(vwPrSenadoresDistritoNacionalUnicoRepository.findByTipoEleccionAndTipoFiltro(ID_SENADORES_33, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        Optional<ActaRespuestaReporteDto> result = invoke(filtros);

        assertThat(result).isPresent();
        assertThat(result.get().getVotosOrgPolitica()).isEqualTo(400);
    }

    @Test
    void senadores33_listaVacia_retornaEmpty() {
        filtros.setIdEleccion(ID_SENADORES_33);
        when(vwPrSenadoresDistritoNacionalUnicoRepository.findByTipoEleccionAndTipoFiltro(ID_SENADORES_33, TIPO_FILTRO_ELECCION))
                .thenReturn(Collections.emptyList());

        assertThat(invoke(filtros)).isEmpty();
    }

    @Test
    void revocatoriaDistrital_listaConRegistro_retornaActaRespuestaConVotos() {
        VwPrRevocatoriaDistrital registro = VwPrRevocatoriaDistrital.builder()
                .totalActas(10).actasContabilizadas(8).actasObservadasEnviadas(1).actasPendientes(1)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 100, 1, 1)))
                .build();
        filtros.setIdEleccion(ID_REVOCATORIA);
        when(vwPrRevocatoriaDistritalRepository.findByTipoEleccionAndTipoFiltro(ID_REVOCATORIA, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        Optional<ActaRespuestaReporteDto> result = invoke(filtros);

        assertThat(result).isPresent();
        assertThat(result.get().getVotosOrgPolitica()).isEqualTo(100);
    }

    @Test
    void revocatoriaDistrital_listaVacia_retornaEmpty() {
        filtros.setIdEleccion(ID_REVOCATORIA);
        when(vwPrRevocatoriaDistritalRepository.findByTipoEleccionAndTipoFiltro(ID_REVOCATORIA, TIPO_FILTRO_ELECCION))
                .thenReturn(Collections.emptyList());

        assertThat(invoke(filtros)).isEmpty();
    }

    @Test
    void idEleccionDesconocido_caeEnDefault_retornaEmpty() {
        // idEleccion=999 no mapea a ningún TipoEleccionEnum → switch default
        filtros.setIdEleccion(999);

        assertThat(invoke(filtros)).isEmpty();
    }

    @Test
    void distritoElectoralConIdCero_seReescribeA15() {
        // Preprocesamiento: tipoFiltro=distrito_electoral + idDistritoElectoral==0 → set 15
        filtros.setIdEleccion(ID_PRESIDENCIAL);
        filtros.setTipoFiltro(TIPO_FILTRO_DISTRITO);
        filtros.setIdDistritoElectoral(0);
        // Con tipoFiltro=distrito_electoral ningún branch interno calza, retorna empty list por defecto
        // El test verifica el efecto colateral en filtros

        invoke(filtros);

        assertThat(filtros.getIdDistritoElectoral()).isEqualTo(15);
    }

    @Test
    void detalleNull_votosOrgPoliticaCero() {
        VwPrPresidenciales registro = VwPrPresidenciales.builder()
                .totalActas(100).actasContabilizadas(80).actasObservadasEnviadas(5).actasPendientes(15)
                .detalle(null)
                .build();
        filtros.setIdEleccion(ID_PRESIDENCIAL);
        when(vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(ID_PRESIDENCIAL, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        Optional<ActaRespuestaReporteDto> result = invoke(filtros);

        assertThat(result).isPresent();
        assertThat(result.get().getVotosOrgPolitica()).isEqualTo(0);
    }

    @Test
    void detalleSinCodigoOpCoincidente_votosOrgPoliticaCero() {
        VwPrPresidenciales registro = VwPrPresidenciales.builder()
                .totalActas(100).actasContabilizadas(80).actasObservadasEnviadas(5).actasPendientes(15)
                .detalle(List.of(detalleConVotos("OTRO_OP", 1234, 1, 1)))
                .build();
        filtros.setIdEleccion(ID_PRESIDENCIAL);
        when(vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(ID_PRESIDENCIAL, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        assertThat(invoke(filtros).get().getVotosOrgPolitica()).isEqualTo(0);
    }

    @Test
    void detalleConEstadoInactivo_votosOrgPoliticaCero() {
        // estado != 1 → filtrado fuera
        VwPrPresidenciales registro = VwPrPresidenciales.builder()
                .totalActas(100).actasContabilizadas(80).actasObservadasEnviadas(5).actasPendientes(15)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 1234, 0, 1)))
                .build();
        filtros.setIdEleccion(ID_PRESIDENCIAL);
        when(vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(ID_PRESIDENCIAL, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        assertThat(invoke(filtros).get().getVotosOrgPolitica()).isEqualTo(0);
    }

    @Test
    void detalleConGraficoDistintoDe1_votosOrgPoliticaCero() {
        VwPrPresidenciales registro = VwPrPresidenciales.builder()
                .totalActas(100).actasContabilizadas(80).actasObservadasEnviadas(5).actasPendientes(15)
                .detalle(List.of(detalleConVotos(CODIGO_OP, 1234, 1, 0)))
                .build();
        filtros.setIdEleccion(ID_PRESIDENCIAL);
        when(vwPrPresidencialesRepository.findByTipoEleccionAndTipoFiltro(ID_PRESIDENCIAL, TIPO_FILTRO_ELECCION))
                .thenReturn(List.of(registro));

        assertThat(invoke(filtros).get().getVotosOrgPolitica()).isEqualTo(0);
    }
}
