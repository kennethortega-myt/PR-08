package pe.gob.onpe.consultaopbackend.model.bd.repository.primary;

/**
 * Nombres de campos, alias de proyección y rutas (path expressions) usados por las
 * agregaciones Mongo de los repositorios VwPr*RepositoryCustom. Centralizar acá evita
 * duplicación de literales (Sonar S1192) y mantiene un solo punto de verdad si cambia
 * el esquema de la vista.
 */
public final class VwPrFields {

    // ===== Match / Criteria field names =====
    public static final String TIPO_ELECCION = "tipoEleccion";
    public static final String TIPO_FILTRO = "tipoFiltro";
    public static final String DISTRITO_ELECTORAL = "distritoElectoral";
    public static final String AMBITO_GEOGRAFICO = "ambitoGeografico";
    public static final String UBIGEO_NIVEL_01 = "ubigeoNivel01";
    public static final String UBIGEO_NIVEL_02 = "ubigeoNivel02";
    public static final String UBIGEO_NIVEL_03 = "ubigeoNivel03";
    public static final String DETALLE_GRAFICO = "detalle.grafico";
    public static final String DETALLE_ESTADO = "detalle.estado";

    // ===== Output / projection aliases =====
    public static final String NOMBRE_AGRUPACION_POLITICA = "nombreAgrupacionPolitica";
    public static final String CODIGO_AGRUPACION_POLITICA = "codigoAgrupacionPolitica";
    public static final String ID_AGRUPACION_POLITICA = "idAgrupacionPolitica";
    public static final String ID_CANDIDATO = "idCandidato";
    public static final String NOMBRE_CANDIDATO = "nombreCandidato";
    public static final String DNI_CANDIDATO = "dniCandidato";
    public static final String LISTA = "lista";
    public static final String POSICION = "posicion";
    public static final String CANDIDATO = "candidato";
    public static final String N_CANDIDATO = "n_candidato";
    public static final String N_TOTAL_VOTOS = "n_total_votos";
    public static final String N_LISTA = "n_lista";
    public static final String N_VOTOS = "n_votos";
    public static final String TOTAL_VOTOS = "totalVotos";
    public static final String TOTAL_VOTOS_EMITIDOS = "totalVotosEmitidos";
    public static final String TOTAL_VOTOS_VALIDOS = "totalVotosValidos";
    public static final String COD_ORG_POLITICA = "codOrgPolitica";
    public static final String ORG_POLITICA = "orgPolitica";
    public static final String VOTOS_VALIDOS = "votosValidos";
    public static final String VOTOS_EMITIDOS = "votosEmitidos";
    public static final String PORCENTAJE_VOTOS_VALIDOS = "porcentajeVotosValidos";
    public static final String PORCENTAJE_VOTOS_EMITIDOS = "porcentajeVotosEmitidos";

    // ===== Path expressions ($ prefix) =====
    public static final String P_DETALLE = "$detalle";
    public static final String P_DETALLE_DESCRIPCION = "$detalle.descripcion";
    public static final String P_DETALLE_C_CODIGO = "$detalle.cCodigo";
    public static final String P_DETALLE_CODIGO = "$detalle.codigo";
    public static final String P_DETALLE_CANDIDATO = "$detalle.candidato";
    public static final String P_DETALLE_CANDIDATO_ID = "$detalle.candidato.id";
    public static final String P_DETALLE_CANDIDATO_VOTOS = "$detalle.candidato.votos";
    public static final String P_DETALLE_CANDIDATO_LISTA = "$detalle.candidato.lista";
    public static final String P_DETALLE_CANDIDATOS = "$detalle.candidatos";
    public static final String P_DETALLE_CANDIDATOS_ID = "$detalle.candidatos.idCandidato";
    public static final String P_DETALLE_CANDIDATOS_VOTOS = "$detalle.candidatos.votos";
    public static final String P_DETALLE_CANDIDATOS_LISTA = "$detalle.candidatos.lista";
    public static final String P_DETALLE_AGRUPACION_POLITICA = "$detalle.agrupacionPolitica";
    public static final String P_DETALLE_N_AGRUPACION_POLITICA = "$detalle.nAgrupacionPolitica";
    public static final String P_DETALLE_VOTOS = "$detalle.votos";
    public static final String P_DETALLE_POSICION = "$detalle.posicion";
    public static final String P_DETALLE_PORC_VOTOS_VALIDOS = "$detalle.porcentajeVotosValidos";
    public static final String P_DETALLE_PORC_VOTOS_EMITIDOS = "$detalle.porcentajeVotosEmitidos";
    public static final String P_MAE_CANDIDATO = "$MaeCandidato";
    public static final String P_MAE_CANDIDATO_NOMBRES = "$MaeCandidato.c_nombres";
    public static final String P_MAE_CANDIDATO_APE_PATERNO = "$MaeCandidato.c_apellido_paterno";
    public static final String P_MAE_CANDIDATO_APE_MATERNO = "$MaeCandidato.c_apellido_materno";
    public static final String MAE_CANDIDATO_DOC_IDENTIDAD = "MaeCandidato.c_documento_identidad";
    public static final String CONCAT = "$concat";

    // ===== Mongo collection / lookup alias =====
    public static final String COL_MAE_CANDIDATO = "mae_candidato";
    public static final String AS_MAE_CANDIDATO = "MaeCandidato";

    private VwPrFields() {
        // utility class
    }
}
