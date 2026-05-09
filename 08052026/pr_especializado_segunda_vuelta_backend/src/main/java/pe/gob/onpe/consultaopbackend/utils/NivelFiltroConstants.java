package pe.gob.onpe.consultaopbackend.utils;

/**
 * Identificadores de los niveles de agregación geográfica/electoral usados como
 * valor de {@code tipoFiltro} en los servicios que navegan la jerarquía
 * (eleccion → ambito → ubigeo nivel 1/2/3 → local de votación / distrito electoral).
 * Centralizar evita literales duplicados (Sonar S1192).
 */
public final class NivelFiltroConstants {

    public static final String TOTAL = "total";
    public static final String ELECCION = "eleccion";
    public static final String AMBITO_GEOGRAFICO = "ambito_geografico";
    public static final String UBIGEO_NIVEL_01 = "ubigeo_nivel_01";
    public static final String UBIGEO_NIVEL_02 = "ubigeo_nivel_02";
    public static final String UBIGEO_NIVEL_03 = "ubigeo_nivel_03";
    public static final String LOCAL_VOTACION = "local_votacion";
    public static final String DISTRITO_ELECTORAL = "distrito_electoral";

    private NivelFiltroConstants() {
        // utility class
    }
}
