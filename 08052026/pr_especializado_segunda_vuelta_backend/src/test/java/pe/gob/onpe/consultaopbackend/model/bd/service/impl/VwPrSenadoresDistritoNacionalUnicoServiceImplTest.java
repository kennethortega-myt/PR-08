package pe.gob.onpe.consultaopbackend.model.bd.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.gob.onpe.consultaopbackend.model.bd.documents.MaeAgrupacionPolitica;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrEleccionBaseDetalle;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrEleccionBaseDetalleCandidato;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrSenadoresDistritoNacionalUnico;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.MaeCandidatoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.MaeCandidatoRepositoryCustom;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrSenadoresDistritoNacionalUnicoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrSenadoresDistritoNacionalUnicoRepositoryCustom;
import pe.gob.onpe.consultaopbackend.model.dto.actas.ActaAgrupacion;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.FiltroParticipanteSenadoresUnicosDto;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.OrganizacionPoliticaSenadoresDto;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.ParticipanteCandidatoSenadoresUnicosDto;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.ParticipanteSenadoresUnicosDto;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VwPrSenadoresDistritoNacionalUnicoServiceImplTest {

    @Mock private VwPrSenadoresDistritoNacionalUnicoRepository vwRepo;
    @Mock private VwPrSenadoresDistritoNacionalUnicoRepositoryCustom vwRepoCustom;
    @Mock private MaeCandidatoRepository maeCandidatoRepository;
    @Mock private MaeCandidatoRepositoryCustom maeCandidatoRepositoryCustom;

    @InjectMocks
    private VwPrSenadoresDistritoNacionalUnicoServiceImpl service;

    @BeforeEach
    void setUp() {
        // El @InjectMocks setea los @Autowired fields por reflexión.
    }

    private VwPrEleccionBaseDetalle detalle(int agrupacion, String codigo, String descripcion,
                                             int votos, int posicion, int grafico,
                                             double porcVal, double porcEm) {
        return VwPrEleccionBaseDetalle.builder()
                .agrupacionPolitica(agrupacion)
                .codigo(codigo)
                .descripcion(descripcion)
                .votos(votos)
                .posicion(posicion)
                .estado(1)
                .grafico(grafico)
                .porcentajeVotosValidos(porcVal)
                .porcentajeVotosEmitidos(porcEm)
                .candidato(List.<VwPrEleccionBaseDetalleCandidato>of())
                .build();
    }

    private VwPrSenadoresDistritoNacionalUnico registroBase() {
        return VwPrSenadoresDistritoNacionalUnico.builder()
                .detalle(List.of(
                        detalle(1, "001", "PARTIDO_A", 100, 1, 1, 50.0, 40.0),
                        detalle(2, "002", "PARTIDO_B", 200, 2, 1, 30.0, 24.0)))
                .build();
    }

    // ===== listarParticipantesPorCandidato (S1488) =====

    @Test
    void listarParticipantesPorCandidato_delegaARepoYRetornaResultado() {
        FiltroParticipanteSenadoresUnicosDto filtros = new FiltroParticipanteSenadoresUnicosDto();
        ParticipanteCandidatoSenadoresUnicosDto cand = ParticipanteCandidatoSenadoresUnicosDto.builder()
                .nombreCandidato("JUAN PEREZ").totalVotosValidos(500).build();
        when(vwRepoCustom.buscarCandidatosGraficoAll(filtros)).thenReturn(List.of(cand));

        List<ParticipanteCandidatoSenadoresUnicosDto> result = service.listarParticipantesPorCandidato(filtros);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getNombreCandidato()).isEqualTo("JUAN PEREZ");
        assertThat(result.get(0).getTotalVotosValidos()).isEqualTo(500);
    }

    @Test
    void listarParticipantesPorCandidato_repoVacio_retornaListaVacia() {
        FiltroParticipanteSenadoresUnicosDto filtros = new FiltroParticipanteSenadoresUnicosDto();
        when(vwRepoCustom.buscarCandidatosGraficoAll(filtros)).thenReturn(Collections.emptyList());

        assertThat(service.listarParticipantesPorCandidato(filtros)).isEmpty();
    }

    // ===== listarOrganizacionPolitica (S1488) =====

    @Test
    void listarOrganizacionPolitica_filtraSoloGrafico1YMapeaDto() {
        VwPrSenadoresDistritoNacionalUnico registroConMezcla = VwPrSenadoresDistritoNacionalUnico.builder()
                .detalle(List.of(
                        detalle(1, "001", "PARTIDO_A", 100, 1, 1, 0, 0),
                        detalle(2, "002", "PARTIDO_B", 200, 2, 0, 0, 0), // grafico=0 → debe filtrarse
                        detalle(3, "003", "PARTIDO_C", 300, 3, 1, 0, 0)))
                .build();
        when(vwRepo.findByTipoEleccionAndTipoFiltro(14, "eleccion"))
                .thenReturn(List.of(registroConMezcla));

        List<OrganizacionPoliticaSenadoresDto> result = service.listarOrganizacionPolitica();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(OrganizacionPoliticaSenadoresDto::getCodigoAgrupacionPolitica)
                .containsExactly(1, 3);
        assertThat(result).extracting(OrganizacionPoliticaSenadoresDto::getNombreAgrupacionPolitica)
                .containsExactly("PARTIDO_A", "PARTIDO_C");
    }

    @Test
    void listarOrganizacionPolitica_repoVacio_retornaListaVacia() {
        when(vwRepo.findByTipoEleccionAndTipoFiltro(14, "eleccion"))
                .thenReturn(Collections.emptyList());

        assertThat(service.listarOrganizacionPolitica()).isEmpty();
    }

    // ===== construirRespuesta vía listarParticipantesUbicacionGeograficaNombre (S1854) =====

    @Test
    void listarParticipantesUbicacionGeograficaNombre_conIdEleccion_aplicaTotalCandidatos() {
        FiltroParticipanteSenadoresUnicosDto filtros = new FiltroParticipanteSenadoresUnicosDto();
        filtros.setTipoFiltro("eleccion");
        filtros.setIdEleccion(15);
        when(vwRepo.findByTipoEleccionAndTipoFiltro(15, "eleccion"))
                .thenReturn(List.of(registroBase()));

        // mock lookup
        ActaAgrupacion ag1 = new ActaAgrupacion();
        ag1.setId(MaeAgrupacionPolitica.builder().id(1L).build());
        ag1.setTotal(5);
        ActaAgrupacion ag2 = new ActaAgrupacion();
        ag2.setId(MaeAgrupacionPolitica.builder().id(2L).build());
        ag2.setTotal(7);
        when(maeCandidatoRepositoryCustom.findByEleccionGroupedByAgrupacionPolitica(15L))
                .thenReturn(List.of(ag1, ag2));

        List<ParticipanteSenadoresUnicosDto> result = service.listarParticipantesUbicacionGeograficaNombre(filtros);

        assertThat(result).hasSize(2);
        // PARTIDO_B (agrupacion=2) → totalCandidatos=7
        assertThat(result.get(0).getNombreAgrupacionPolitica()).isEqualTo("PARTIDO_B");
        assertThat(result.get(0).getTotalCandidatos()).isEqualTo(7);
        // PARTIDO_A (agrupacion=1) → totalCandidatos=5
        assertThat(result.get(1).getNombreAgrupacionPolitica()).isEqualTo("PARTIDO_A");
        assertThat(result.get(1).getTotalCandidatos()).isEqualTo(5);
    }

    @Test
    void listarParticipantesUbicacionGeograficaNombre_repoVacio_retornaListaVacia() {
        FiltroParticipanteSenadoresUnicosDto filtros = new FiltroParticipanteSenadoresUnicosDto();
        filtros.setTipoFiltro("eleccion");
        filtros.setIdEleccion(15);
        when(vwRepo.findByTipoEleccionAndTipoFiltro(15, "eleccion"))
                .thenReturn(Collections.emptyList());

        assertThat(service.listarParticipantesUbicacionGeograficaNombre(filtros)).isEmpty();
    }

    @Test
    void listarParticipantesUbicacionGeograficaNombre_filtroNoMapeado_retornaVacio() {
        FiltroParticipanteSenadoresUnicosDto filtros = new FiltroParticipanteSenadoresUnicosDto();
        // sin tipoFiltro → ningún branch matchea
        assertThat(service.listarParticipantesUbicacionGeograficaNombre(filtros)).isEmpty();
    }
}
