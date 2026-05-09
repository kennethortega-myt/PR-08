package pe.gob.onpe.presentacionbackend.utils.enums;

import lombok.Getter;

@Getter
public enum TipoEleccionEnum {

    PRESIDENCIAL(10L,"Presidencial");

    private final Long codigo;
    private final String descripcion;
    private final String descripcionAlternativa;


    TipoEleccionEnum(Long codigo, String descripcion) {
        this(codigo, descripcion, descripcion);
    }

    TipoEleccionEnum(Long codigo, String descripcion, String descripcionAlternativa) {
        this.codigo = codigo;
        this.descripcion = descripcion;
        this.descripcionAlternativa = descripcionAlternativa;
    }


    public static String obtenerDescripcion(Long codigo) {
        for (TipoEleccionEnum a : values()) {
            if (a.codigo.compareTo(codigo) == 0) {
                return a.getDescripcion();
            }
        }
        return "Todos";
    }

    public static String obtenerDescripcionAlternativa(int codigo) {
        Long codigoLong = (long) codigo;
        for (TipoEleccionEnum a : values()) {
            if (a.codigo.compareTo(codigoLong) == 0) {
                return a.getDescripcionAlternativa();
            }
        }
        return "Todos";
    }
}
