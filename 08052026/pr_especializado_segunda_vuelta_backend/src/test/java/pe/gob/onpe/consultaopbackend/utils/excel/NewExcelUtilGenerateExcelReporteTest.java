package pe.gob.onpe.consultaopbackend.utils.excel;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pe.gob.onpe.consultaopbackend.model.dto.resumengeneral.ActaRespuestaReporteDto;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Golden master / characterization tests para {@link NewExcelUtil#generateExcelReporte}.
 * Estos tests congelan el comportamiento actual para detectar regresiones
 * cuando se refactorice la complejidad cognitiva (S3776). No comparan bytes literales:
 * parsean el workbook resultante y assertean estructura semántica (hojas, celdas,
 * hyperlinks, merged regions, etc.).
 */
class NewExcelUtilGenerateExcelReporteTest {

    private static final String CABECERA_HEADER_BASE_LAST = "ELECTORES HÁBILES";
    private static final int FILA_CABECERA = 8;

    private NewExcelUtil sut;

    @BeforeEach
    void setUp() {
        sut = new NewExcelUtil();
        ReflectionTestUtils.setField(sut, "urlConsultaOpBackend", "http://test.local");
    }

    // ============== Helpers para fixture =================

    private List<String> headerCabeceraGeneral() {
        return List.of("TIPO DE ELECCIÓN", "ÁMBITO", "REGIÓN / CONTINENTE", "PROVINCIA / PAÍS",
                "DISTRITO / CIUDAD", "LOCAL DE VOTACIÓN", "NÚMERO DE MESA", "ESTADO DEL ACTA", "ELECTORES HÁBILES");
    }

    private List<String> rowBase() {
        return new java.util.ArrayList<>(List.of(
                "Presidencial", "Departamental", "Lima", "Lima",
                "Miraflores", "Local A", "M001", "Computada", "300"));
    }

    private ExcelDto excelDtoConCodigoOp() {
        // Header: 9 generales + "VOTOS OBTENIDOS" + 3 acta/resolucion = 13 cols
        List<String> header = new java.util.ArrayList<>(headerCabeceraGeneral());
        header.add("VOTOS OBTENIDOS");
        header.addAll(List.of("VER ACTAS", "", "VER RESOLUCIÓN(ES)"));

        java.util.ArrayList<String> row = new java.util.ArrayList<>(rowBase());
        row.add("150"); // votos OP
        row.add(NewExcelUtil.ACTA + "http://test.local/actas/file?id=ACT1");
        row.add(NewExcelUtil.RESOLUCION + "http://test.local/actas/file?id=RES1");

        return ExcelDto.builder()
                .name(NewExcelUtil.REPORTE)
                .sheetDtos(List.of(SheetDto.builder()
                        .name(NewExcelUtil.REPORTE)
                        .headerDto(HeaderDto.builder().name(header).build())
                        .rowDtos(List.of(RowDto.builder().values(row).build()))
                        .build()))
                .build();
    }

    private ExcelDto excelDtoConListaOrgPolitica(List<String> orgPoliticas, List<String> votosPorOrg) {
        // Header: 9 generales + N orgPoliticas + 3 acta/resolucion
        List<String> header = new java.util.ArrayList<>(headerCabeceraGeneral());
        header.addAll(orgPoliticas);
        header.addAll(List.of("VER ACTAS", "", "VER RESOLUCIÓN(ES)"));

        java.util.ArrayList<String> row = new java.util.ArrayList<>(rowBase());
        row.addAll(votosPorOrg);
        row.add(NewExcelUtil.ACTA + "http://test.local/actas/file?id=ACT2");
        row.add(NewExcelUtil.RESOLUCION + "http://test.local/actas/file?id=RES2");

        return ExcelDto.builder()
                .name(NewExcelUtil.REPORTE)
                .sheetDtos(List.of(SheetDto.builder()
                        .name(NewExcelUtil.REPORTE)
                        .headerDto(HeaderDto.builder().name(header).build())
                        .rowDtos(List.of(RowDto.builder().values(row).build()))
                        .build()))
                .build();
    }

    private ExcelDto excelDtoSinCodigoOpNiOrgPolitica() {
        // Header: 9 generales + 3 acta/resolucion = 12 cols
        List<String> header = new java.util.ArrayList<>(headerCabeceraGeneral());
        header.addAll(List.of("VER ACTAS", "", "VER RESOLUCIÓN(ES)"));

        java.util.ArrayList<String> row = new java.util.ArrayList<>(rowBase());
        row.add(NewExcelUtil.ACTA + "http://test.local/actas/file?id=ACT3");
        row.add(NewExcelUtil.RESOLUCION + "http://test.local/actas/file?id=RES3");

        return ExcelDto.builder()
                .name(NewExcelUtil.REPORTE)
                .sheetDtos(List.of(SheetDto.builder()
                        .name(NewExcelUtil.REPORTE)
                        .headerDto(HeaderDto.builder().name(header).build())
                        .rowDtos(List.of(RowDto.builder().values(row).build()))
                        .build()))
                .build();
    }

    private ExcelDto excelDtoVacio() {
        return ExcelDto.builder()
                .name(NewExcelUtil.REPORTE)
                .sheetDtos(List.of(SheetDto.builder()
                        .name(NewExcelUtil.REPORTE)
                        .headerDto(HeaderDto.builder().name(headerCabeceraGeneral()).build())
                        .rowDtos(Collections.emptyList())
                        .build()))
                .build();
    }

    private ActaRespuestaReporteDto totalesCompletos() {
        return ActaRespuestaReporteDto.builder()
                .totalActas(100)
                .contabilizadas(80)
                .enviadasJee(5)
                .pendientesJee(15)
                .fechaActualizacion(new Date())
                .totalElectoresHabiles(10000)
                .totalAsistentes(8000)
                .totalAusentes(2000)
                .votosOrgPolitica(2500)
                .build();
    }

    private Workbook leerWorkbook(byte[] bytes) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(bytes));
    }

    // ============== Tests =================

    @Test
    void escenario1_dtoVacioSinTotales_generaWorkbookConSoloCabecera() throws IOException {
        byte[] bytes = sut.generateExcelReporte(null, excelDtoVacio(), null, null, 1);

        assertThat(bytes).isNotEmpty();
        try (Workbook wb = leerWorkbook(bytes)) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(1);
            Sheet sheet = wb.getSheet(NewExcelUtil.REPORTE);
            assertThat(sheet).isNotNull();
            // No hay rowDtos, así que no se crea la fila de cabecera (la condición rowDtoList no isEmpty)
            // El método solo entra al if(sheetDto.getHeaderDto() != null) y crea la cabecera
            Row header = sheet.getRow(FILA_CABECERA);
            assertThat(header).isNotNull();
            assertThat(header.getCell(0).getStringCellValue()).isEqualTo("TIPO DE ELECCIÓN");
            assertThat(header.getCell(8).getStringCellValue()).isEqualTo(CABECERA_HEADER_BASE_LAST);
        }
    }

    @Test
    void escenario2_codigoOpConTotalesTipoReporte1_generaTituloFilasYDatos() throws IOException {
        byte[] bytes = sut.generateExcelReporte(null, excelDtoConCodigoOp(), "OP01", totalesCompletos(), 1);

        assertThat(bytes).isNotEmpty();
        try (Workbook wb = leerWorkbook(bytes)) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo(NewExcelUtil.REPORTE);

            // Título (fila 1, columna 1)
            assertThat(sheet.getRow(1).getCell(1).getStringCellValue())
                    .isEqualTo("REPORTE DEL MÓDULO ESPECIALIZADO");

            // Fila 3: Fecha + Acta contabilizadas + Electores hábiles
            Row row3 = sheet.getRow(3);
            assertThat(row3.getCell(0).getStringCellValue()).isEqualTo("Fecha y hora de actualización: ");
            assertThat(row3.getCell(2).getStringCellValue()).isEqualTo("Acta contabilizadas: ");
            assertThat((int) row3.getCell(3).getNumericCellValue()).isEqualTo(80);
            assertThat(row3.getCell(5).getStringCellValue()).isEqualTo("Electores hábiles: ");
            assertThat((int) row3.getCell(6).getNumericCellValue()).isEqualTo(10000);

            // Fila 4: Total actas + Acta envío JEE + Electores asistentes
            Row row4 = sheet.getRow(4);
            assertThat(row4.getCell(0).getStringCellValue()).isEqualTo("Total de actas : ");
            assertThat((int) row4.getCell(1).getNumericCellValue()).isEqualTo(100);
            assertThat((int) row4.getCell(3).getNumericCellValue()).isEqualTo(5);
            assertThat((int) row4.getCell(6).getNumericCellValue()).isEqualTo(8000);

            // Fila 5: Votos OP + Actas pendientes + Electores ausentes
            Row row5 = sheet.getRow(5);
            assertThat(row5.getCell(0).getStringCellValue()).isEqualTo("Votos obtenidos por la OP :");
            assertThat((int) row5.getCell(1).getNumericCellValue()).isEqualTo(2500);
            assertThat((int) row5.getCell(3).getNumericCellValue()).isEqualTo(15);
            assertThat((int) row5.getCell(6).getNumericCellValue()).isEqualTo(2000);

            // Cabecera en fila 8
            Row header = sheet.getRow(FILA_CABECERA);
            assertThat(header.getCell(9).getStringCellValue()).isEqualTo("VOTOS OBTENIDOS");

            // Fila de datos en fila 9
            Row data = sheet.getRow(FILA_CABECERA + 1);
            assertThat(data.getCell(0).getStringCellValue()).isEqualTo("Presidencial");
            assertThat(data.getCell(8).getStringCellValue()).isEqualTo("300");
            assertThat(data.getCell(9).getStringCellValue()).isEqualTo("150");

            // Hyperlinks: ACTA va en columna k=10, RESOLUCION en k=11→k+1=12
            assertThat(data.getCell(10).getHyperlink()).isNotNull();
            assertThat(data.getCell(10).getHyperlink().getAddress())
                    .isEqualTo("http://test.local/actas/file?id=ACT1");
            assertThat(data.getCell(12).getHyperlink()).isNotNull();
            assertThat(data.getCell(12).getHyperlink().getAddress())
                    .isEqualTo("http://test.local/actas/file?id=RES1");
        }
    }

    @Test
    void escenario3_codigoOpConTotalesTipoReporte2_omiteFila3YElectores() throws IOException {
        byte[] bytes = sut.generateExcelReporte(null, excelDtoConCodigoOp(), "OP01", totalesCompletos(), 2);

        try (Workbook wb = leerWorkbook(bytes)) {
            Sheet sheet = wb.getSheetAt(0);

            // Fila 3 NO debe tener "Electores hábiles" (col 5) cuando tipoReporte != 1
            Row row3 = sheet.getRow(3);
            assertThat(row3.getCell(5)).isNull();

            // Fila 5 (votos OP / pendientes / ausentes) no se crea cuando tipoReporte != 1
            assertThat(sheet.getRow(5)).isNull();
        }
    }

    @Test
    void escenario4_listaOrgPoliticaConVotos_renderizaColumnasDinamicas() throws IOException {
        List<String> orgs = List.of("PARTIDO_A", "PARTIDO_B", "PARTIDO_C");
        List<String> votos = List.of("100", "200", "50");
        byte[] bytes = sut.generateExcelReporte(orgs, excelDtoConListaOrgPolitica(orgs, votos),
                null, totalesCompletos(), 1);

        try (Workbook wb = leerWorkbook(bytes)) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(FILA_CABECERA);
            // columnas 9, 10, 11 = orgs políticas
            assertThat(header.getCell(9).getStringCellValue()).isEqualTo("PARTIDO_A");
            assertThat(header.getCell(10).getStringCellValue()).isEqualTo("PARTIDO_B");
            assertThat(header.getCell(11).getStringCellValue()).isEqualTo("PARTIDO_C");

            Row data = sheet.getRow(FILA_CABECERA + 1);
            assertThat(data.getCell(9).getStringCellValue()).isEqualTo("100");
            assertThat(data.getCell(10).getStringCellValue()).isEqualTo("200");
            assertThat(data.getCell(11).getStringCellValue()).isEqualTo("50");

            // Hyperlinks: ACTA en col 12 (9 + 3 orgs), RESOLUCION en col k+1 = 14
            assertThat(data.getCell(12).getHyperlink()).isNotNull();
            assertThat(data.getCell(14).getHyperlink()).isNotNull();
        }
    }

    @Test
    void escenario5_sinCodigoOpNiOrgPolitica_generaCabeceraReducida() throws IOException {
        byte[] bytes = sut.generateExcelReporte(null, excelDtoSinCodigoOpNiOrgPolitica(), null, null, 1);

        try (Workbook wb = leerWorkbook(bytes)) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(FILA_CABECERA);
            // 9 cabeceras generales + 3 acta/resolucion = 12 columnas
            assertThat(header.getCell(11).getStringCellValue()).isEqualTo("VER RESOLUCIÓN(ES)");
            assertThat(header.getCell(12)).isNull();

            // Hyperlinks: ACTA en col 9, RESOLUCION en col k+1 = 11
            Row data = sheet.getRow(FILA_CABECERA + 1);
            assertThat(data.getCell(9).getHyperlink()).isNotNull();
            assertThat(data.getCell(11).getHyperlink()).isNotNull();
        }
    }

    @Test
    void escenario6_dosFilasDeDatos_aplicaEstilosAlternosYFooter() throws IOException {
        // 2 filas para verificar el alterno (estiloAlterno cuando i % 2 != 0)
        java.util.ArrayList<String> row1 = new java.util.ArrayList<>(rowBase());
        row1.add(NewExcelUtil.ACTA + "http://test.local/actas/file?id=A1");
        row1.add(NewExcelUtil.RESOLUCION + "http://test.local/actas/file?id=R1");

        java.util.ArrayList<String> row2 = new java.util.ArrayList<>(rowBase());
        row2.set(0, "Diputados");
        row2.add(NewExcelUtil.ACTA + "http://test.local/actas/file?id=A2");
        row2.add(NewExcelUtil.RESOLUCION + "http://test.local/actas/file?id=R2");

        List<String> header = new java.util.ArrayList<>(headerCabeceraGeneral());
        header.addAll(List.of("VER ACTAS", "", "VER RESOLUCIÓN(ES)"));

        ExcelDto dto = ExcelDto.builder()
                .name(NewExcelUtil.REPORTE)
                .sheetDtos(List.of(SheetDto.builder()
                        .name(NewExcelUtil.REPORTE)
                        .headerDto(HeaderDto.builder().name(header).build())
                        .rowDtos(List.of(RowDto.builder().values(row1).build(),
                                RowDto.builder().values(row2).build()))
                        .build()))
                .build();

        byte[] bytes = sut.generateExcelReporte(null, dto, null, null, 1);

        try (Workbook wb = leerWorkbook(bytes)) {
            Sheet sheet = wb.getSheetAt(0);
            Row data1 = sheet.getRow(FILA_CABECERA + 1);
            Row data2 = sheet.getRow(FILA_CABECERA + 2);
            assertThat(data1.getCell(0).getStringCellValue()).isEqualTo("Presidencial");
            assertThat(data2.getCell(0).getStringCellValue()).isEqualTo("Diputados");

            // Footer aparece 2 filas después de la última fila de datos
            int footerRowIdx = FILA_CABECERA + 2 + 2;
            Row footer = sheet.getRow(footerRowIdx);
            assertThat(footer).isNotNull();
            Cell footerCell = footer.getCell(0);
            assertThat(footerCell.getStringCellValue())
                    .isEqualTo("Documento exportado desde el Sistema de Presentación de Resultados");
        }
    }

    @Test
    void escenario7_mergedRegionsCabeceraConCodigoOp() throws IOException {
        byte[] bytes = sut.generateExcelReporte(null, excelDtoConCodigoOp(), "OP01", null, 1);

        try (Workbook wb = leerWorkbook(bytes)) {
            Sheet sheet = wb.getSheetAt(0);
            // Con codigoOp: actaInicio=10, actaFin=11, resolInicio=12, resolFin=14
            List<CellRangeAddress> merges = sheet.getMergedRegions();
            boolean encontradoActa = merges.stream()
                    .anyMatch(r -> r.getFirstRow() == FILA_CABECERA && r.getFirstColumn() == 10 && r.getLastColumn() == 11);
            boolean encontradoResol = merges.stream()
                    .anyMatch(r -> r.getFirstRow() == FILA_CABECERA && r.getFirstColumn() == 12 && r.getLastColumn() == 14);
            assertThat(encontradoActa).as("merge cabecera ACTAS [10-11]").isTrue();
            assertThat(encontradoResol).as("merge cabecera RESOLUCIONES [12-14]").isTrue();
        }
    }

    @Test
    void escenario8_mergedRegionsCabeceraConOrgPolitica() throws IOException {
        List<String> orgs = List.of("P_A", "P_B");
        List<String> votos = List.of("10", "20");
        byte[] bytes = sut.generateExcelReporte(orgs, excelDtoConListaOrgPolitica(orgs, votos), null, null, 1);

        try (Workbook wb = leerWorkbook(bytes)) {
            Sheet sheet = wb.getSheetAt(0);
            // Con 2 orgs: actaInicio=11, actaFin=12, resolInicio=13, resolFin=15
            List<CellRangeAddress> merges = sheet.getMergedRegions();
            boolean encontradoActa = merges.stream()
                    .anyMatch(r -> r.getFirstRow() == FILA_CABECERA && r.getFirstColumn() == 11 && r.getLastColumn() == 12);
            boolean encontradoResol = merges.stream()
                    .anyMatch(r -> r.getFirstRow() == FILA_CABECERA && r.getFirstColumn() == 13 && r.getLastColumn() == 15);
            assertThat(encontradoActa).as("merge ACTAS con 2 orgs [11-12]").isTrue();
            assertThat(encontradoResol).as("merge RESOLUCIONES con 2 orgs [13-15]").isTrue();
        }
    }
}
