package pe.gob.onpe.consultaopbackend.model.bd.repository.primary;

import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Repository;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrSenadoresDistritoElectoralMultiple;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritomultiple.*;

import java.util.Arrays;
import java.util.List;

import static pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrFields.*;

@Repository
public class VwPrSenadoresDistritoElectoralMultipleRepositoryCustom {
	private MongoOperations mongoOperations;

	public VwPrSenadoresDistritoElectoralMultipleRepositoryCustom(MongoOperations mongoOperations) {
		this.mongoOperations = mongoOperations;
	}

	public  List<ResponseParticipanteSenadorDistritoMultipleDto> participantesUbicacionGeograficaNombre(RequestParticipanteSenadorDistritoMultipleDto filtroParticipanteNombreDto) {
	    Criteria criteriaFiltro = Criteria.where(TIPO_ELECCION).is(filtroParticipanteNombreDto.getIdEleccion())
	        .and(DISTRITO_ELECTORAL).is(filtroParticipanteNombreDto.getIdDistritoElectoral())
	        .and(TIPO_FILTRO).is(filtroParticipanteNombreDto.getTipoFiltro());

	    Aggregation aggregation = Aggregation.newAggregation(
	    		Aggregation.match(criteriaFiltro),
		   	    Aggregation.unwind(P_DETALLE),
		   	    Aggregation.sort(Sort.by(Sort.Order.desc(P_DETALLE_VOTOS), Sort.Order.asc(P_DETALLE_POSICION))),
		   	    Aggregation.project()
		   	    	.and(P_DETALLE_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		   	    	.and(P_DETALLE_CODIGO).as(CODIGO_AGRUPACION_POLITICA)
		   	    	.and(P_DETALLE_DESCRIPCION).as(NOMBRE_AGRUPACION_POLITICA)
		   	    	.and(P_DETALLE_VOTOS).as(TOTAL_VOTOS_VALIDOS)
		   	    	.and(P_DETALLE_PORC_VOTOS_VALIDOS).as(PORCENTAJE_VOTOS_VALIDOS)
		   	    	.and(P_DETALLE_PORC_VOTOS_EMITIDOS).as(PORCENTAJE_VOTOS_EMITIDOS)
		   	    	.and(P_DETALLE_POSICION).as(POSICION)
		   	);

		AggregationResults<ResponseParticipanteSenadorDistritoMultipleDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoElectoralMultiple.class, ResponseParticipanteSenadorDistritoMultipleDto.class);
		return results.getMappedResults();
	}

	public  List<ResponseParticipanteCandidatoSenadorDistritoMultipleDto> participantesCandidato(RequestParticipanteCandidatoSenadorDistritoMultipleDto filtroParticipanteCandidatoDto) {
	    Criteria criteriaFiltro = Criteria.where(TIPO_ELECCION).is(filtroParticipanteCandidatoDto.getIdEleccion())
	        .and(DISTRITO_ELECTORAL).is(filtroParticipanteCandidatoDto.getIdDistritoElectoral())
	        .and(TIPO_FILTRO).is(filtroParticipanteCandidatoDto.getTipoFiltro());

	    Aggregation aggregation = Aggregation.newAggregation(
	    		Aggregation.match(criteriaFiltro),
		    	Aggregation.unwind(P_DETALLE),
		    	Aggregation.unwind(P_DETALLE_CANDIDATOS),
		    	Aggregation.project()
		    	 	.and(P_DETALLE_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_DESCRIPCION).as(NOMBRE_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_CODIGO).as(CODIGO_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_CANDIDATOS_ID).as(N_CANDIDATO)
		    	    .and(P_DETALLE_CANDIDATOS_VOTOS).as(N_VOTOS)
		    	    .and(P_DETALLE_CANDIDATOS_LISTA).as(N_LISTA),
		    	Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
		    	Aggregation.unwind(P_MAE_CANDIDATO, true),
		    	Aggregation.project()
		    	 	.and(ID_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    	    .and(NOMBRE_AGRUPACION_POLITICA).as(NOMBRE_AGRUPACION_POLITICA)
		    	    .and(CODIGO_AGRUPACION_POLITICA).as(CODIGO_AGRUPACION_POLITICA)
		    	    .and(context -> new Document(CONCAT, Arrays.asList(
		    	            P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
		    	        ))).as(NOMBRE_CANDIDATO)
		    	    .and(MAE_CANDIDATO_DOC_IDENTIDAD).as(DNI_CANDIDATO)
		    	    .and(N_VOTOS).as(TOTAL_VOTOS_EMITIDOS)
		    	    .and(N_LISTA).as(LISTA),
		    	Aggregation.sort(Sort.by(Sort.Order.desc(TOTAL_VOTOS_EMITIDOS), Sort.Order.asc(ID_AGRUPACION_POLITICA), Sort.Order.asc(LISTA)))
		    );

		AggregationResults<ResponseParticipanteCandidatoSenadorDistritoMultipleDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoElectoralMultiple.class, ResponseParticipanteCandidatoSenadorDistritoMultipleDto.class);
		return results.getMappedResults();
	}

	public  List<ResponseParticipanteCandidatoSenadorDistritoMultipleDto> participantesCandidatoOrganizacion(RequestParticipanteCandidatoOrganizacionSenadorDistritoMultipleDto filtroParticipanteCandidatoNombreDto) {
	    Criteria criteriaFiltro = Criteria.where(TIPO_ELECCION).is(filtroParticipanteCandidatoNombreDto.getIdEleccion())
	        .and(DISTRITO_ELECTORAL).is(filtroParticipanteCandidatoNombreDto.getIdDistritoElectoral())
	        .and(TIPO_FILTRO).is(filtroParticipanteCandidatoNombreDto.getTipoFiltro());
	    Criteria criteriaFiltro1 = Criteria.where(ID_AGRUPACION_POLITICA).is(filtroParticipanteCandidatoNombreDto.getIdAgrupacionPolitica());

    	Aggregation aggregation = Aggregation.newAggregation(
    			Aggregation.match(criteriaFiltro),
		    	Aggregation.unwind(P_DETALLE),
		    	Aggregation.unwind(P_DETALLE_CANDIDATOS),
		    	Aggregation.project()
		    	  	.and(P_DETALLE_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_DESCRIPCION).as(NOMBRE_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_CODIGO).as(CODIGO_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_CANDIDATOS_ID).as(N_CANDIDATO)
		    	    .and(P_DETALLE_CANDIDATOS_LISTA).as(N_LISTA)
		    	    .and(P_DETALLE_CANDIDATOS_VOTOS).as(N_VOTOS),
		    	Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
		    	Aggregation.unwind(P_MAE_CANDIDATO, true),
		    	Aggregation.project()
		    		.and(ID_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    	    .and(NOMBRE_AGRUPACION_POLITICA).as(NOMBRE_AGRUPACION_POLITICA)
		    	    .and(CODIGO_AGRUPACION_POLITICA).as(CODIGO_AGRUPACION_POLITICA)
		    	    .and(context -> new Document(CONCAT, Arrays.asList(
		    	            P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
		    	        ))).as(NOMBRE_CANDIDATO)
		    	    .and(MAE_CANDIDATO_DOC_IDENTIDAD).as(DNI_CANDIDATO)
		    	    .and(N_VOTOS).as(TOTAL_VOTOS_EMITIDOS)
		    	    .and(N_LISTA).as(LISTA),
		    	Aggregation.match(criteriaFiltro1),
		    	Aggregation.sort(Sort.by(Sort.Order.desc(TOTAL_VOTOS_EMITIDOS), Sort.Order.asc(LISTA)))
		    );

		AggregationResults<ResponseParticipanteCandidatoSenadorDistritoMultipleDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoElectoralMultiple.class, ResponseParticipanteCandidatoSenadorDistritoMultipleDto.class);
		return results.getMappedResults();
	}

	public  List<ParticipanteSenadoresDistritoMultipleReporteDto> participantesUbicacionGeograficaNombreReporte(FiltroEleccionSenadoresMultipleReporteDto filtroParticipanteNombreDto) {
	    Criteria criteriaFiltro = Criteria.where(TIPO_ELECCION).is(filtroParticipanteNombreDto.getIdEleccion())
	        .and(DISTRITO_ELECTORAL).is(filtroParticipanteNombreDto.getIdDistritoElectoral())
	        .and(TIPO_FILTRO).is(filtroParticipanteNombreDto.getTipoFiltro());

	    Aggregation aggregation = Aggregation.newAggregation(
	    		Aggregation.match(criteriaFiltro),
		   	    Aggregation.unwind(P_DETALLE),
		        //Aggregation.sort(Sort.by(Sort.Order.desc("$detalle.votos"), Sort.Order.asc("$detalle.posicion"))),
		   	    Aggregation.project()
		   	    	.and(P_DETALLE_POSICION).as(POSICION)
		   	    	.and(P_DETALLE_AGRUPACION_POLITICA).as("nAgrupacionPolitica")
		   	    	.and(P_DETALLE_CODIGO).as(COD_ORG_POLITICA)
		   	    	.and(P_DETALLE_DESCRIPCION).as(ORG_POLITICA)
		   	    	.and(P_DETALLE_VOTOS).as(TOTAL_VOTOS)
		   	    	.and(P_DETALLE_PORC_VOTOS_VALIDOS).as(VOTOS_VALIDOS)
		   	    	.and(P_DETALLE_PORC_VOTOS_EMITIDOS).as(VOTOS_EMITIDOS),
		   	    Aggregation.sort(Sort.by(Sort.Order.desc(TOTAL_VOTOS), Sort.Order.asc(POSICION)))
		   	);

		AggregationResults<ParticipanteSenadoresDistritoMultipleReporteDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoElectoralMultiple.class, ParticipanteSenadoresDistritoMultipleReporteDto.class);
		return results.getMappedResults();
	}

	public  List<ParticipanteCandidatoSenadoresDistritoMultipleReporteDto> participantesCandidatoReporte(FiltroEleccionSenadoresMultipleReporteDto filtroParticipanteCandidatoDto) {
	    Criteria criteriaFiltro = Criteria.where(TIPO_ELECCION).is(filtroParticipanteCandidatoDto.getIdEleccion())
	        .and(DISTRITO_ELECTORAL).is(filtroParticipanteCandidatoDto.getIdDistritoElectoral())
	        .and(TIPO_FILTRO).is(filtroParticipanteCandidatoDto.getTipoFiltro());

	    Aggregation aggregation = Aggregation.newAggregation(
	    		Aggregation.match(criteriaFiltro),
		    	Aggregation.unwind(P_DETALLE),
		    	Aggregation.unwind(P_DETALLE_CANDIDATOS),
		    	Aggregation.project()
		    	 	.and(P_DETALLE_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_DESCRIPCION).as(NOMBRE_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_CODIGO).as(CODIGO_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_CANDIDATOS_ID).as(N_CANDIDATO)
		    	    .and(P_DETALLE_CANDIDATOS_LISTA).as(N_LISTA)
		    	    .and(P_DETALLE_CANDIDATOS_VOTOS).as(N_VOTOS),
		    	Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
		    	Aggregation.unwind(P_MAE_CANDIDATO, true),
		    	Aggregation.project()
		    	 	.and(ID_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    		.and(CODIGO_AGRUPACION_POLITICA).as(COD_ORG_POLITICA)
		    	    //.and("nombreAgrupacionPolitica").as("nombreAgrupacionPolitica")
		    	    .and(context -> new Document(CONCAT, Arrays.asList(
		    	            P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
		    	        ))).as(NOMBRE_CANDIDATO)
		    	    //.and("MaeCandidato.c_documento_identidad").as("dniCandidato")
		    	    .and(N_VOTOS).as(TOTAL_VOTOS)
		    	    .and(N_LISTA).as(LISTA),
		    	Aggregation.sort(Sort.by(Sort.Order.desc(TOTAL_VOTOS), Sort.Order.asc(ID_AGRUPACION_POLITICA), Sort.Order.asc(LISTA))),
		    	Aggregation.limit(30)
		    );

		AggregationResults<ParticipanteCandidatoSenadoresDistritoMultipleReporteDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoElectoralMultiple.class, ParticipanteCandidatoSenadoresDistritoMultipleReporteDto.class);
		return results.getMappedResults();
	}

	public  List<ParticipanteCandidatoSenadoresDistritoMultipleReporteDto> participantesCandidatoOrganizacionReporte(FiltroEleccionSenadoresMultipleCandidatoOrganizacionReporteDto filtroParticipanteCandidatoNombreDto) {
	    Criteria criteriaFiltro = Criteria.where(TIPO_ELECCION).is(filtroParticipanteCandidatoNombreDto.getIdEleccion())
	        .and(DISTRITO_ELECTORAL).is(filtroParticipanteCandidatoNombreDto.getIdDistritoElectoral())
	        .and(TIPO_FILTRO).is(filtroParticipanteCandidatoNombreDto.getTipoFiltro());
	    Criteria criteriaFiltro1 = Criteria.where(ID_AGRUPACION_POLITICA).is(filtroParticipanteCandidatoNombreDto.getIdAgrupacionPolitica());

    	Aggregation aggregation = Aggregation.newAggregation(
    			Aggregation.match(criteriaFiltro),
		    	Aggregation.unwind(P_DETALLE),
		    	Aggregation.unwind(P_DETALLE_CANDIDATOS),
		    	Aggregation.project()
		    	  	.and(P_DETALLE_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    	    .and(P_DETALLE_DESCRIPCION).as(ORG_POLITICA)
		    	    .and(P_DETALLE_CODIGO).as(COD_ORG_POLITICA)
		    	    .and(P_DETALLE_CANDIDATOS_ID).as(N_CANDIDATO)
		    	    .and(P_DETALLE_CANDIDATOS_LISTA).as(N_LISTA)
		    	    .and(P_DETALLE_CANDIDATOS_VOTOS).as(N_VOTOS),
		    	Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
		    	Aggregation.unwind(P_MAE_CANDIDATO, true),
		    	Aggregation.project()
		    		.and(ID_AGRUPACION_POLITICA).as(ID_AGRUPACION_POLITICA)
		    	    .and(ORG_POLITICA).as(ORG_POLITICA)
		    	    .and(COD_ORG_POLITICA).as(COD_ORG_POLITICA)
		    	    .and(context -> new Document(CONCAT, Arrays.asList(
		    	            P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
		    	        ))).as(NOMBRE_CANDIDATO)
		    	    //.and("MaeCandidato.c_documento_identidad").as("dniCandidato")
		    	    .and(N_VOTOS).as(TOTAL_VOTOS)
		    	    .and(N_LISTA).as(LISTA),
		    	Aggregation.match(criteriaFiltro1),
		    	Aggregation.sort(Sort.by(Sort.Order.desc(TOTAL_VOTOS), Sort.Order.asc(LISTA)))
		    );

		AggregationResults<ParticipanteCandidatoSenadoresDistritoMultipleReporteDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoElectoralMultiple.class, ParticipanteCandidatoSenadoresDistritoMultipleReporteDto.class);
		return results.getMappedResults();
	}
}
