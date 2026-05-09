package pe.gob.onpe.consultaopbackend.model.bd.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrDiputados;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrParlamentoAndino;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrPresidenciales;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrRevocatoriaDistrital;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrSenadoresDistritoElectoralMultiple;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrSenadoresDistritoNacionalUnico;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrDiputadosRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrParlamentoAndinoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrPresidencialesRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrRevocatoriaDistritalRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrSenadoresDistritoElectoralMultipleRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrSenadoresDistritoNacionalUnicoRepository;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValidarPorcentajeServiceImplTest {

    private static final String TIPO_FILTRO = "eleccion";

    @Mock private VwPrPresidencialesRepository presidencialesRepo;
    @Mock private VwPrDiputadosRepository diputadosRepo;
    @Mock private VwPrSenadoresDistritoElectoralMultipleRepository senadores27Repo;
    @Mock private VwPrSenadoresDistritoNacionalUnicoRepository senadores33Repo;
    @Mock private VwPrParlamentoAndinoRepository parlamentoRepo;
    @Mock private VwPrRevocatoriaDistritalRepository revocatoriaRepo;

    @InjectMocks
    private ValidarPorcentajeServiceImpl service;

    @Test
    void presidencial_listaConRegistro_retornaPorcentaje() {
        VwPrPresidenciales registro = VwPrPresidenciales.builder()
                .porcentajeActasContabilizadas(85.5).build();
        when(presidencialesRepo.findByTipoEleccionAndTipoFiltro(10, TIPO_FILTRO))
                .thenReturn(List.of(registro));

        assertThat(service.obtenerPorcentageContabilizado(10)).isEqualTo(85.5);
    }

    @Test
    void presidencial_listaVacia_retornaCero() {
        when(presidencialesRepo.findByTipoEleccionAndTipoFiltro(10, TIPO_FILTRO))
                .thenReturn(Collections.emptyList());
        assertThat(service.obtenerPorcentageContabilizado(10)).isEqualTo(0.0);
    }

    @Test
    void diputados_listaConRegistro_retornaPorcentaje() {
        VwPrDiputados registro = VwPrDiputados.builder()
                .porcentajeActasContabilizadas(72.0).build();
        when(diputadosRepo.findByTipoEleccionAndTipoFiltro(13, TIPO_FILTRO))
                .thenReturn(List.of(registro));

        assertThat(service.obtenerPorcentageContabilizado(13)).isEqualTo(72.0);
    }

    @Test
    void diputados_listaVacia_retornaCero() {
        when(diputadosRepo.findByTipoEleccionAndTipoFiltro(13, TIPO_FILTRO))
                .thenReturn(Collections.emptyList());
        assertThat(service.obtenerPorcentageContabilizado(13)).isEqualTo(0.0);
    }

    @Test
    void parlamentoAndino_listaConRegistro_retornaPorcentaje() {
        VwPrParlamentoAndino registro = VwPrParlamentoAndino.builder()
                .porcentajeActasContabilizadas(60.0).build();
        when(parlamentoRepo.findByTipoEleccionAndTipoFiltro(12, TIPO_FILTRO))
                .thenReturn(List.of(registro));

        assertThat(service.obtenerPorcentageContabilizado(12)).isEqualTo(60.0);
    }

    @Test
    void parlamentoAndino_listaVacia_retornaCero() {
        when(parlamentoRepo.findByTipoEleccionAndTipoFiltro(12, TIPO_FILTRO))
                .thenReturn(Collections.emptyList());
        assertThat(service.obtenerPorcentageContabilizado(12)).isEqualTo(0.0);
    }

    @Test
    void senadores27_listaConRegistro_retornaPorcentaje() {
        VwPrSenadoresDistritoElectoralMultiple registro = VwPrSenadoresDistritoElectoralMultiple.builder()
                .porcentajeActasContabilizadas(45.0).build();
        when(senadores27Repo.findByTipoEleccionAndTipoFiltro(14, TIPO_FILTRO))
                .thenReturn(List.of(registro));

        assertThat(service.obtenerPorcentageContabilizado(14)).isEqualTo(45.0);
    }

    @Test
    void senadores27_listaVacia_retornaCero() {
        when(senadores27Repo.findByTipoEleccionAndTipoFiltro(14, TIPO_FILTRO))
                .thenReturn(Collections.emptyList());
        assertThat(service.obtenerPorcentageContabilizado(14)).isEqualTo(0.0);
    }

    @Test
    void senadores33_listaConRegistro_retornaPorcentaje() {
        VwPrSenadoresDistritoNacionalUnico registro = VwPrSenadoresDistritoNacionalUnico.builder()
                .porcentajeActasContabilizadas(33.3).build();
        when(senadores33Repo.findByTipoEleccionAndTipoFiltro(15, TIPO_FILTRO))
                .thenReturn(List.of(registro));

        assertThat(service.obtenerPorcentageContabilizado(15)).isEqualTo(33.3);
    }

    @Test
    void senadores33_listaVacia_retornaCero() {
        when(senadores33Repo.findByTipoEleccionAndTipoFiltro(15, TIPO_FILTRO))
                .thenReturn(Collections.emptyList());
        assertThat(service.obtenerPorcentageContabilizado(15)).isEqualTo(0.0);
    }

    @Test
    void revocatoriaDistrital_listaConRegistro_retornaPorcentaje() {
        VwPrRevocatoriaDistrital registro = VwPrRevocatoriaDistrital.builder()
                .porcentajeActasContabilizadas(99.9).build();
        when(revocatoriaRepo.findByTipoEleccionAndTipoFiltro(7, TIPO_FILTRO))
                .thenReturn(List.of(registro));

        assertThat(service.obtenerPorcentageContabilizado(7)).isEqualTo(99.9);
    }

    @Test
    void revocatoriaDistrital_listaVacia_retornaCero() {
        when(revocatoriaRepo.findByTipoEleccionAndTipoFiltro(7, TIPO_FILTRO))
                .thenReturn(Collections.emptyList());
        assertThat(service.obtenerPorcentageContabilizado(7)).isEqualTo(0.0);
    }

    @Test
    void idEleccionInvalido_lanzaIllegalArgumentException() {
        assertThatThrownBy(() -> service.obtenerPorcentageContabilizado(999))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ID de elección no válido");
    }
}
