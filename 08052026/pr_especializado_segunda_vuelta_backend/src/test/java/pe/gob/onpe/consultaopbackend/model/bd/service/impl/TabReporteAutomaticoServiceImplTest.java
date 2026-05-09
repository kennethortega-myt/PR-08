package pe.gob.onpe.consultaopbackend.model.bd.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.ObjetoReporte10porciento;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.ObjetoReporte20porciento;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.ObjetoReporte5porciento;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabReporteAutomatico;
import pe.gob.onpe.consultaopbackend.model.bd.repository.secondary.TabReporteAutomaticoRepository;
import pe.gob.onpe.consultaopbackend.model.dto.reporteautomatico.TabReporteAutomaticoReqDto;
import pe.gob.onpe.consultaopbackend.model.dto.reporteautomatico.TabReporteAutomaticoResDto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TabReporteAutomaticoServiceImplTest {

    @Mock
    private TabReporteAutomaticoRepository repository;

    @InjectMocks
    private TabReporteAutomaticoServiceImpl service;

    @Captor
    private ArgumentCaptor<TabReporteAutomatico> savedCaptor;

    private static final String ID = "abc-123";
    private TabReporteAutomatico baseEntity;

    @BeforeEach
    void setUp() {
        baseEntity = TabReporteAutomatico.builder()
                .id(ID)
                .eleccion("EG2026")
                .eleccionId(10)
                .fechaInicio(LocalDate.of(2026, 4, 1))
                .horaInicio(LocalTime.of(8, 0))
                .tipoReporte(1)
                .estado(1)
                .tipoGeneracionReporte(1)
                .tipoGeneracionReporteValorCron(30)
                .expresionCron("0 0/30 * * * *")
                .build();
    }

    private TabReporteAutomaticoReqDto baseReq() {
        TabReporteAutomaticoReqDto req = new TabReporteAutomaticoReqDto();
        req.setUsuario("tester");
        return req;
    }

    @Test
    void actualizar_idNoEncontrado_retornaNullYNoGuarda() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        TabReporteAutomaticoResDto result = service.actualizar(ID, baseReq());

        assertThat(result).isNull();
        verify(repository, never()).save(any());
    }

    @Test
    void actualizar_todosCamposNull_soloActualizaAuditoria() {
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        TabReporteAutomaticoResDto result = service.actualizar(ID, baseReq());

        verify(repository).save(savedCaptor.capture());
        TabReporteAutomatico saved = savedCaptor.getValue();
        // Campos no enviados quedan como estaban
        assertThat(saved.getFechaInicio()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(saved.getHoraInicio()).isEqualTo(LocalTime.of(8, 0));
        assertThat(saved.getTipoReporte()).isEqualTo(1);
        assertThat(saved.getEstado()).isEqualTo(1);
        // Auditoría se actualiza igual
        assertThat(saved.getCAudUsuarioModificacion()).isEqualTo("tester");
        assertThat(saved.getDAudFechaModificacion()).isNotNull();
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(ID);
    }

    @Test
    void actualizar_actualizaSoloFechaInicio() {
        TabReporteAutomaticoReqDto req = baseReq();
        req.setFechaInicio(LocalDate.of(2026, 5, 15));
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getFechaInicio()).isEqualTo(LocalDate.of(2026, 5, 15));
        assertThat(savedCaptor.getValue().getHoraInicio()).isEqualTo(LocalTime.of(8, 0));
    }

    @Test
    void actualizar_actualizaSoloHoraInicio() {
        TabReporteAutomaticoReqDto req = baseReq();
        req.setHoraInicio(LocalTime.of(14, 30));
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getHoraInicio()).isEqualTo(LocalTime.of(14, 30));
    }

    @Test
    void actualizar_actualizaTipoReporteYEstado() {
        TabReporteAutomaticoReqDto req = baseReq();
        req.setTipoReporte(2);
        req.setEstado(0);
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getTipoReporte()).isEqualTo(2);
        assertThat(savedCaptor.getValue().getEstado()).isEqualTo(0);
    }

    @Test
    void actualizar_tipoGeneracion1ConVal_seteaCronValorYExpresionCronCadaMinutos() {
        TabReporteAutomaticoReqDto req = baseReq();
        req.setTipoGeneracionReporte(1);
        req.setTipoGeneracionReporteVal(15);
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        TabReporteAutomatico saved = savedCaptor.getValue();
        assertThat(saved.getTipoGeneracionReporte()).isEqualTo(1);
        assertThat(saved.getTipoGeneracionReporteValorCron()).isEqualTo(15);
        assertThat(saved.getExpresionCron()).isEqualTo("0 0/15 * * * *");
    }

    @Test
    void actualizar_tipoGeneracion1ConVal60_seteaExpresionCronCadaHoras() {
        // tiempo >= 60 dispara la rama "cada hora"
        TabReporteAutomaticoReqDto req = baseReq();
        req.setTipoGeneracionReporte(1);
        req.setTipoGeneracionReporteVal(120); // 2h
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        TabReporteAutomatico saved = savedCaptor.getValue();
        assertThat(saved.getTipoGeneracionReporteValorCron()).isEqualTo(120);
        assertThat(saved.getExpresionCron()).isEqualTo("0 0 0/2 * * *");
    }

    @Test
    void actualizar_tipoGeneracion1SinVal_noTocaCronValorNiExpresion() {
        TabReporteAutomaticoReqDto req = baseReq();
        req.setTipoGeneracionReporte(1);
        // val no enviado
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        TabReporteAutomatico saved = savedCaptor.getValue();
        assertThat(saved.getTipoGeneracionReporte()).isEqualTo(1);
        // No se modifica el valor previo
        assertThat(saved.getTipoGeneracionReporteValorCron()).isEqualTo(30);
        assertThat(saved.getExpresionCron()).isEqualTo("0 0/30 * * * *");
    }

    @Test
    void actualizar_tipoGeneracion2ConValYEntidadConDefaultsNull_inicializaTodos() {
        TabReporteAutomatico entidadSinDefaults = TabReporteAutomatico.builder()
                .id(ID)
                .eleccion("EG2026")
                .eleccionId(10)
                .tipoGeneracionReporte(1)
                .build();
        TabReporteAutomaticoReqDto req = baseReq();
        req.setTipoGeneracionReporte(2);
        req.setTipoGeneracionReporteVal(5);
        when(repository.findById(ID)).thenReturn(Optional.of(entidadSinDefaults));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        TabReporteAutomatico saved = savedCaptor.getValue();
        assertThat(saved.getTipoGeneracionReporte()).isEqualTo(2);
        assertThat(saved.getTipoGeneracionReporteValor()).isEqualTo(5);
        assertThat(saved.getTiempoConsultaReporte()).isEqualTo(1);
        assertThat(saved.getReporte5porciento()).isNotNull();
        assertThat(saved.getReporte10porciento()).isNotNull();
        assertThat(saved.getReporte20porciento()).isNotNull();
    }

    @Test
    void actualizar_tipoGeneracion2EntidadConDefaultsExistentes_noLosSobrescribe() {
        ObjetoReporte5porciento existente5 = ObjetoReporte5porciento.builder().build();
        ObjetoReporte10porciento existente10 = ObjetoReporte10porciento.builder().build();
        ObjetoReporte20porciento existente20 = ObjetoReporte20porciento.builder().build();
        TabReporteAutomatico entidadConDefaults = TabReporteAutomatico.builder()
                .id(ID)
                .tipoGeneracionReporte(2)
                .tiempoConsultaReporte(7)
                .reporte5porciento(existente5)
                .reporte10porciento(existente10)
                .reporte20porciento(existente20)
                .build();
        TabReporteAutomaticoReqDto req = baseReq();
        req.setTipoGeneracionReporte(2);
        req.setTipoGeneracionReporteVal(10);
        when(repository.findById(ID)).thenReturn(Optional.of(entidadConDefaults));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        TabReporteAutomatico saved = savedCaptor.getValue();
        assertThat(saved.getTiempoConsultaReporte()).isEqualTo(7);
        assertThat(saved.getReporte5porciento()).isSameAs(existente5);
        assertThat(saved.getReporte10porciento()).isSameAs(existente10);
        assertThat(saved.getReporte20porciento()).isSameAs(existente20);
    }

    @Test
    void actualizar_tipoGeneracion2SinVal_noTocaValorPeroAplicaDefaults() {
        TabReporteAutomatico entidadSinDefaults = TabReporteAutomatico.builder()
                .id(ID)
                .tipoGeneracionReporte(1)
                .tipoGeneracionReporteValor(20)
                .build();
        TabReporteAutomaticoReqDto req = baseReq();
        req.setTipoGeneracionReporte(2);
        // val no enviado

        when(repository.findById(ID)).thenReturn(Optional.of(entidadSinDefaults));

        service.actualizar(ID, req);

        verify(repository).save(savedCaptor.capture());
        TabReporteAutomatico saved = savedCaptor.getValue();
        assertThat(saved.getTipoGeneracionReporteValor()).isEqualTo(20); // sin cambios
        assertThat(saved.getTiempoConsultaReporte()).isEqualTo(1);
        assertThat(saved.getReporte5porciento()).isNotNull();
    }

    @Test
    void actualizar_dtoVal_eligeValorCronCuandoTipoEs1() {
        baseEntity.setTipoGeneracionReporte(1);
        baseEntity.setTipoGeneracionReporteValorCron(45);
        baseEntity.setTipoGeneracionReporteValor(99);
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        TabReporteAutomaticoResDto result = service.actualizar(ID, baseReq());

        assertThat(result.getTipoGeneracionReporteVal()).isEqualTo(45);
    }

    @Test
    void actualizar_dtoVal_eligeValorCuandoTipoEs2() {
        baseEntity.setTipoGeneracionReporte(2);
        baseEntity.setTipoGeneracionReporteValorCron(45);
        baseEntity.setTipoGeneracionReporteValor(10);
        when(repository.findById(ID)).thenReturn(Optional.of(baseEntity));

        TabReporteAutomaticoResDto result = service.actualizar(ID, baseReq());

        assertThat(result.getTipoGeneracionReporteVal()).isEqualTo(10);
    }

    @Test
    void actualizar_dtoFechaHoraNullCuandoEntidadLasTieneNull() {
        TabReporteAutomatico entidadSinFechas = TabReporteAutomatico.builder()
                .id(ID)
                .eleccion("EG2026")
                .eleccionId(10)
                .build();
        when(repository.findById(ID)).thenReturn(Optional.of(entidadSinFechas));

        TabReporteAutomaticoResDto result = service.actualizar(ID, baseReq());

        assertThat(result.getFechaInicio()).isNull();
        assertThat(result.getHoraInicio()).isNull();
    }

    // ===== obtenerTodos (cubre el S3358 antes del refactor) =====

    @Test
    void obtenerTodos_repoVacio_retornaListaVacia() {
        when(repository.findAll()).thenReturn(Collections.emptyList());

        List<TabReporteAutomaticoResDto> result = service.obtenerTodos();

        assertThat(result).isEmpty();
    }

    @Test
    void obtenerTodos_unRegistroTipoGeneracion1_mapeaCronYActivo() {
        TabReporteAutomatico entidad = TabReporteAutomatico.builder()
                .id("rep-1")
                .eleccion("EG2026")
                .eleccionId(10)
                .fechaInicio(LocalDate.of(2026, 4, 1))
                .horaInicio(LocalTime.of(8, 0))
                .tipoReporte(1)
                .tipoGeneracionReporte(1)
                .tipoGeneracionReporteValorCron(30)
                .tipoGeneracionReporteValor(99)
                .estado(1)
                .build();
        when(repository.findAll()).thenReturn(List.of(entidad));

        List<TabReporteAutomaticoResDto> result = service.obtenerTodos();

        assertThat(result).hasSize(1);
        TabReporteAutomaticoResDto dto = result.get(0);
        assertThat(dto.getId()).isEqualTo("rep-1");
        assertThat(dto.getEleccion()).isEqualTo("EG2026");
        assertThat(dto.getEleccionId()).isEqualTo(10);
        assertThat(dto.getFechaInicio()).isEqualTo("2026-04-01");
        assertThat(dto.getHoraInicio()).isEqualTo("08:00");
        assertThat(dto.getTipoReporte()).isEqualTo(1);
        assertThat(dto.getTipoGeneracionReporte()).isEqualTo(1);
        // tipo=1 → debe usar valorCron
        assertThat(dto.getTipoGeneracionReporteVal()).isEqualTo(30);
        assertThat(dto.getEstado()).isEqualTo(1);
        assertThat(dto.getEstadoDescripcion()).isEqualTo("Activo");
    }

    @Test
    void obtenerTodos_unRegistroTipoGeneracion2_mapeaValorYInactivo() {
        TabReporteAutomatico entidad = TabReporteAutomatico.builder()
                .id("rep-2")
                .eleccion("EG2026")
                .eleccionId(10)
                .fechaInicio(LocalDate.of(2026, 4, 1))
                .horaInicio(LocalTime.of(9, 30))
                .tipoReporte(2)
                .tipoGeneracionReporte(2)
                .tipoGeneracionReporteValorCron(30)
                .tipoGeneracionReporteValor(10)
                .estado(0)
                .build();
        when(repository.findAll()).thenReturn(List.of(entidad));

        List<TabReporteAutomaticoResDto> result = service.obtenerTodos();

        assertThat(result).hasSize(1);
        TabReporteAutomaticoResDto dto = result.get(0);
        // tipo=2 → debe usar valor (porcentaje), no valorCron
        assertThat(dto.getTipoGeneracionReporteVal()).isEqualTo(10);
        assertThat(dto.getEstado()).isEqualTo(0);
        assertThat(dto.getEstadoDescripcion()).isEqualTo("Inactivo");
    }

    @Test
    void obtenerTodos_multiplesRegistros_mapeaTodosPreservandoOrden() {
        TabReporteAutomatico r1 = TabReporteAutomatico.builder()
                .id("a").eleccion("EG2026").eleccionId(10)
                .fechaInicio(LocalDate.of(2026, 4, 1)).horaInicio(LocalTime.of(8, 0))
                .tipoReporte(1).tipoGeneracionReporte(1).tipoGeneracionReporteValorCron(30)
                .estado(1).build();
        TabReporteAutomatico r2 = TabReporteAutomatico.builder()
                .id("b").eleccion("EG2026").eleccionId(10)
                .fechaInicio(LocalDate.of(2026, 4, 2)).horaInicio(LocalTime.of(9, 0))
                .tipoReporte(2).tipoGeneracionReporte(2).tipoGeneracionReporteValor(20)
                .estado(0).build();
        when(repository.findAll()).thenReturn(List.of(r1, r2));

        List<TabReporteAutomaticoResDto> result = service.obtenerTodos();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(TabReporteAutomaticoResDto::getId).containsExactly("a", "b");
        assertThat(result).extracting(TabReporteAutomaticoResDto::getEstadoDescripcion)
                .containsExactly("Activo", "Inactivo");
        assertThat(result).extracting(TabReporteAutomaticoResDto::getTipoGeneracionReporteVal)
                .containsExactly(30, 20);
    }
}
