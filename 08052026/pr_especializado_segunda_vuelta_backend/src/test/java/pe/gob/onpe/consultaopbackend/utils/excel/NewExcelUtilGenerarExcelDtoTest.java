package pe.gob.onpe.consultaopbackend.utils.excel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pe.gob.onpe.consultaopbackend.model.dto.reporte.ActasResponseReporteDto;
import pe.gob.onpe.consultaopbackend.model.dto.reporte.ReporteRespuestaDto;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NewExcelUtilGenerarExcelDtoTest {

    private NewExcelUtil util;

    @BeforeEach
    void setUp() {
        util = new NewExcelUtil();
        ReflectionTestUtils.setField(util, "urlConsultaOpBackend", "http://test.local");
    }

    private ActasResponseReporteDto registroBase() {
        return ActasResponseReporteDto.builder()
                .descripcionEleccion("Presidencial")
                .descripcionAmbitoGeografico("Departamental")
                .ubigeoNivel01("Lima").ubigeoNivel02("Lima").ubigeoNivel03("Miraflores")
                .nombreLocalVotacion("Local A").codigoMesa("M001")
                .descripcionEstadoActa("Computada")
                .totalElectoresHabiles(300).totalVotosEmitidos(280)
                .build();
    }

    @Test
    void registrosVacios_excelDtoSinHeader() {
        ReporteRespuestaDto reporte = ReporteRespuestaDto.builder()
                .registrosReporte(Collections.emptyList())
                .listaOrgPolitica(Collections.emptyList())
                .build();

        ExcelDto result = util.generarExcelDto(reporte, null);

        assertThat(result.getName()).isEqualTo(NewExcelUtil.REPORTE);
        assertThat(result.getSheetDtos()).hasSize(1);
        assertThat(result.getSheetDtos().get(0).getRowDtos()).isEmpty();
        // header es null cuando no hay registros
        assertThat(result.getSheetDtos().get(0).getHeaderDto().getName()).isNull();
    }

    @Test
    void conCodigoOp_headerIncluyeVotosObtenidos() {
        ActasResponseReporteDto registro = registroBase();
        ReporteRespuestaDto reporte = ReporteRespuestaDto.builder()
                .registrosReporte(List.of(registro))
                .listaOrgPolitica(Collections.emptyList())
                .build();

        ExcelDto result = util.generarExcelDto(reporte, "OP01");

        List<String> header = result.getSheetDtos().get(0).getHeaderDto().getName();
        assertThat(header).contains("VOTOS OBTENIDOS");
        // Row debe tener totalVotosEmitidos en la posición de votos
        List<String> row = result.getSheetDtos().get(0).getRowDtos().get(0).getValues();
        assertThat(row).contains("280"); // totalVotosEmitidos
    }

    @Test
    void conListaOrgPolitica_headerExpande() {
        ActasResponseReporteDto registro = registroBase();
        registro.setListaVotosOrgPolitica(List.of(100, 200, 50));
        ReporteRespuestaDto reporte = ReporteRespuestaDto.builder()
                .registrosReporte(List.of(registro))
                .listaOrgPolitica(List.of("PARTIDO_A", "PARTIDO_B", "PARTIDO_C"))
                .build();

        ExcelDto result = util.generarExcelDto(reporte, null);

        List<String> header = result.getSheetDtos().get(0).getHeaderDto().getName();
        assertThat(header).contains("PARTIDO_A", "PARTIDO_B", "PARTIDO_C");
        List<String> row = result.getSheetDtos().get(0).getRowDtos().get(0).getValues();
        assertThat(row).contains("100", "200", "50");
    }

    @Test
    void conListaOrgPoliticaPeroSinVotos_rellenaConVacios() {
        ActasResponseReporteDto registro = registroBase();
        registro.setListaVotosOrgPolitica(null);
        ReporteRespuestaDto reporte = ReporteRespuestaDto.builder()
                .registrosReporte(List.of(registro))
                .listaOrgPolitica(List.of("PARTIDO_A", "PARTIDO_B"))
                .build();

        ExcelDto result = util.generarExcelDto(reporte, null);

        List<String> row = result.getSheetDtos().get(0).getRowDtos().get(0).getValues();
        // listaVotosOrgPolitica null → rellena con strings vacíos del tamaño de listaOrgPolitica
        long emptyCount = row.stream().filter(""::equals).count();
        assertThat(emptyCount).isGreaterThanOrEqualTo(2);
    }

    @Test
    void sinCodigoOpNiOrgPolitica_headerSoloGeneral() {
        ActasResponseReporteDto registro = registroBase();
        ReporteRespuestaDto reporte = ReporteRespuestaDto.builder()
                .registrosReporte(List.of(registro))
                .listaOrgPolitica(Collections.emptyList())
                .build();

        ExcelDto result = util.generarExcelDto(reporte, null);

        List<String> header = result.getSheetDtos().get(0).getHeaderDto().getName();
        assertThat(header).doesNotContain("VOTOS OBTENIDOS");
        assertThat(header).contains("VER ACTAS", "VER RESOLUCIÓN(ES)");
    }

    @Test
    void conArchivoActaId_rowIncluyeUrlConPrefixACTA() {
        ActasResponseReporteDto registro = registroBase();
        registro.setArchivoActaId(List.of("act-1"));
        registro.setArchivoResolucionId(List.of("res-1"));
        ReporteRespuestaDto reporte = ReporteRespuestaDto.builder()
                .registrosReporte(List.of(registro))
                .listaOrgPolitica(Collections.emptyList())
                .build();

        ExcelDto result = util.generarExcelDto(reporte, null);

        List<String> row = result.getSheetDtos().get(0).getRowDtos().get(0).getValues();
        // El último o penúltimo elemento debe contener el prefix ACTA y la URL
        boolean hasActaUrl = row.stream().anyMatch(v -> v.contains(NewExcelUtil.ACTA) && v.contains("act-1"));
        boolean hasResolUrl = row.stream().anyMatch(v -> v.contains(NewExcelUtil.RESOLUCION) && v.contains("res-1"));
        assertThat(hasActaUrl).isTrue();
        assertThat(hasResolUrl).isTrue();
    }
}
