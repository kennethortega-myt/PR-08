package pe.gob.onpe.consultaopbackend.utils.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TipoReporteEnum {
    ACTAS_GENERALES(1,"Reporte general de actas"),
    ACTAS_OBSERVADAS(2,"Reporte de actas - JEE"),
    TABLA_RESULTADO(3,"Reporte de estado de actas");

    private final Integer codigo;
    private final String descripcion;


    public static String obtenerDescripcion(Integer codigo) {
        for (TipoReporteEnum a : values()) {
            if (a.codigo.compareTo(codigo) == 0) {
                return a.getDescripcion();
            }
        }
        return "Todos";
    }
}
