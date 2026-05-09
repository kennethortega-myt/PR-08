package pe.gob.onpe.consultaopbackend.model.bd.repository.primary;

import org.bson.Document;
import org.springframework.data.domain.*;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Repository;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrSenadoresDistritoNacionalUnico;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.FiltroEleccionSenadoresUnicosReporteDto;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.FiltroParticipanteSenadoresUnicosDto;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.ParticipanteCandidatoSenadoresUnicosDto;
import pe.gob.onpe.consultaopbackend.model.dto.senadoresdistritounico.ParticipanteSenadoresUnicosReporteDto;

import java.util.Arrays;
import java.util.List;

import static pe.gob.onpe.consultaopbackend.model.bd.repository.primary.VwPrFields.*;

@Repository
public class VwPrSenadoresDistritoNacionalUnicoRepositoryCustom {

	private MongoOperations mongoOperations;

	public VwPrSenadoresDistritoNacionalUnicoRepositoryCustom(MongoOperations mongoOperations) {
		super();
		this.mongoOperations = mongoOperations;
	}

	public Page<ParticipanteCandidatoSenadoresUnicosDto> buscarCandidatosGraficoPaginado(FiltroParticipanteSenadoresUnicosDto filtroParticipanteDto, int numeroPagina, int tamanioPagina) {

		Criteria filterCriteria = Criteria.where(TIPO_ELECCION).is(filtroParticipanteDto.getIdEleccion())
				.and(TIPO_FILTRO).is(filtroParticipanteDto.getTipoFiltro())
				.and(DETALLE_GRAFICO).is(1);

		if(filtroParticipanteDto.getIdAmbitoGeografico() != null && filtroParticipanteDto.getIdAmbitoGeografico() != 0) {
			filterCriteria.and(AMBITO_GEOGRAFICO).is(filtroParticipanteDto.getIdAmbitoGeografico());
		}
		if(filtroParticipanteDto.getUbigeoNivel1() != null && filtroParticipanteDto.getUbigeoNivel1() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_01).is(filtroParticipanteDto.getUbigeoNivel1());
		}
		if(filtroParticipanteDto.getUbigeoNivel2() != null && filtroParticipanteDto.getUbigeoNivel2() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_02).is(filtroParticipanteDto.getUbigeoNivel2());
		}
		if(filtroParticipanteDto.getUbigeoNivel3() != null && filtroParticipanteDto.getUbigeoNivel3() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_03).is(filtroParticipanteDto.getUbigeoNivel3());
		}


	    Pageable pageable = PageRequest.of(numeroPagina, tamanioPagina);

	    // Agregación para obtener el total de elementos
	    Aggregation totalAggregation = Aggregation.newAggregation(
	        Aggregation.match(filterCriteria),
	        Aggregation.unwind(P_DETALLE),
	        Aggregation.unwind(P_DETALLE_CANDIDATO),
	        Aggregation.project()
	            .and("detalle.descripcion").as(NOMBRE_AGRUPACION_POLITICA)
	            .and("detalle.cCodigo").as(CODIGO_AGRUPACION_POLITICA)
	            .and("detalle.candidato.votos").as(TOTAL_VOTOS_EMITIDOS)
	            .and("detalle.candidato.lista").as(LISTA)
				.and("detalle.candidato.id").as(ID_CANDIDATO),
			Aggregation.sort(Sort.Direction.DESC, TOTAL_VOTOS_EMITIDOS)
	    );
	    AggregationResults<ParticipanteCandidatoSenadoresUnicosDto> totalResults = this.mongoOperations.aggregate(totalAggregation, VwPrSenadoresDistritoNacionalUnico.class, ParticipanteCandidatoSenadoresUnicosDto.class);
	    long total = totalResults.getMappedResults().size();

	    // Agregación para obtener los resultados paginados
	    Aggregation aggregation = Aggregation.newAggregation(
	        Aggregation.match(filterCriteria),
	        Aggregation.unwind(P_DETALLE),
	        Aggregation.unwind(P_DETALLE_CANDIDATO),
	        //Aggregation.lookup("mae_candidato", "detalle.cCandidato.id", "id", "mae_candidato"),
	        //Aggregation.unwind("$mae_candidato", true),
	        Aggregation.project()
	            .and("detalle.descripcion").as(NOMBRE_AGRUPACION_POLITICA)
	            .and("detalle.cCodigo").as(CODIGO_AGRUPACION_POLITICA)
	            //.and("mae_candidato.c_nombres").as("nombreCandidato")
	            //.and("mae_candidato.documentoIdentidad").as("dniCandidato")
	            .and("detalle.candidato.votos").as(TOTAL_VOTOS_EMITIDOS)
	            .and("detalle.candidato.lista").as(LISTA)
				.and("detalle.candidato.id").as(ID_CANDIDATO),
			Aggregation.sort(Sort.Direction.DESC, TOTAL_VOTOS_EMITIDOS),
	        Aggregation.skip(pageable.getPageNumber() * pageable.getPageSize()),
	        Aggregation.limit(pageable.getPageSize())
	    );


	    AggregationResults<ParticipanteCandidatoSenadoresUnicosDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoNacionalUnico.class, ParticipanteCandidatoSenadoresUnicosDto.class);
	    List<ParticipanteCandidatoSenadoresUnicosDto> mappedResults = results.getMappedResults();

	    return new PageImpl<>(mappedResults, pageable, total);
	}


	public List<ParticipanteCandidatoSenadoresUnicosDto> buscarCandidatosGraficoAll(FiltroParticipanteSenadoresUnicosDto filtroParticipanteDto) {

		Criteria filterCriteria = Criteria.where(TIPO_ELECCION).is(filtroParticipanteDto.getIdEleccion())
				.and(TIPO_FILTRO).is(filtroParticipanteDto.getTipoFiltro())
				.and(DETALLE_GRAFICO).is(1);

		if(filtroParticipanteDto.getIdAmbitoGeografico() != null && filtroParticipanteDto.getIdAmbitoGeografico() != 0) {
			filterCriteria.and(AMBITO_GEOGRAFICO).is(filtroParticipanteDto.getIdAmbitoGeografico());
		}
		if(filtroParticipanteDto.getUbigeoNivel1() != null && filtroParticipanteDto.getUbigeoNivel1() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_01).is(filtroParticipanteDto.getUbigeoNivel1());
		}
		if(filtroParticipanteDto.getUbigeoNivel2() != null && filtroParticipanteDto.getUbigeoNivel2() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_02).is(filtroParticipanteDto.getUbigeoNivel2());
		}
		if(filtroParticipanteDto.getUbigeoNivel3() != null && filtroParticipanteDto.getUbigeoNivel3() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_03).is(filtroParticipanteDto.getUbigeoNivel3());
		}

		// Agregación para obtener los resultados
		Aggregation aggregation = Aggregation.newAggregation(
				Aggregation.match(filterCriteria),
				Aggregation.unwind(P_DETALLE),
				Aggregation.unwind(P_DETALLE_CANDIDATO),
				Aggregation.project()
						.and(P_DETALLE_DESCRIPCION).as(NOMBRE_AGRUPACION_POLITICA)
						.and(P_DETALLE_C_CODIGO).as(CODIGO_AGRUPACION_POLITICA)
						.and(P_DETALLE_CANDIDATO_ID).as(N_CANDIDATO)
						.and(P_DETALLE_CANDIDATO_VOTOS).as(N_TOTAL_VOTOS)
						.and(P_DETALLE_CANDIDATO_LISTA).as(N_LISTA)
				// Otros campos que desees mantener
				,
				Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
				Aggregation.unwind(P_MAE_CANDIDATO, true),
				Aggregation.project()
						.and(NOMBRE_AGRUPACION_POLITICA).as(NOMBRE_AGRUPACION_POLITICA)
						.and(CODIGO_AGRUPACION_POLITICA).as(CODIGO_AGRUPACION_POLITICA)
						.and(context -> new Document(CONCAT, Arrays.asList(
								P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
						))).as(NOMBRE_CANDIDATO)
						.and(MAE_CANDIDATO_DOC_IDENTIDAD).as(DNI_CANDIDATO)
						.and(N_TOTAL_VOTOS).as(TOTAL_VOTOS_VALIDOS)
						.and(N_LISTA).as(LISTA),
				Aggregation.sort(Sort.Direction.DESC, TOTAL_VOTOS_VALIDOS)
		);

		AggregationResults<ParticipanteCandidatoSenadoresUnicosDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoNacionalUnico.class, ParticipanteCandidatoSenadoresUnicosDto.class);

        return results.getMappedResults();
	}

	public List<ParticipanteCandidatoSenadoresUnicosDto> buscarCandidatosAgrupacionPoliticaNombre(FiltroParticipanteSenadoresUnicosDto filtroParticipanteDto) {

		Criteria filterCriteria = Criteria.where(TIPO_ELECCION).is(filtroParticipanteDto.getIdEleccion())
				.and(TIPO_FILTRO).is(filtroParticipanteDto.getTipoFiltro())
				.and(DETALLE_GRAFICO).is(1);

		if(filtroParticipanteDto.getIdAmbitoGeografico() != null && filtroParticipanteDto.getIdAmbitoGeografico() != 0) {
			filterCriteria.and(AMBITO_GEOGRAFICO).is(filtroParticipanteDto.getIdAmbitoGeografico());
		}
		if(filtroParticipanteDto.getUbigeoNivel1() != null && filtroParticipanteDto.getUbigeoNivel1() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_01).is(filtroParticipanteDto.getUbigeoNivel1());
		}
		if(filtroParticipanteDto.getUbigeoNivel2() != null && filtroParticipanteDto.getUbigeoNivel2() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_02).is(filtroParticipanteDto.getUbigeoNivel2());
		}
		if(filtroParticipanteDto.getUbigeoNivel3() != null && filtroParticipanteDto.getUbigeoNivel3() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_03).is(filtroParticipanteDto.getUbigeoNivel3());
		}

		Criteria criteriaFiltroAdicional = Criteria.where(CODIGO_AGRUPACION_POLITICA).is(filtroParticipanteDto.getIdAgrupacionPolitica());
		if(filtroParticipanteDto.getNombreCandidato() != null && !filtroParticipanteDto.getNombreCandidato().isEmpty()) {
			criteriaFiltroAdicional.and(NOMBRE_CANDIDATO).regex(filtroParticipanteDto.getNombreCandidato(), "i");
		}

		// Agregación para obtener los resultados
		Aggregation aggregation = Aggregation.newAggregation(
				Aggregation.match(filterCriteria),
				Aggregation.unwind(P_DETALLE),
				Aggregation.unwind(P_DETALLE_CANDIDATO),
				Aggregation.project()
						.and(P_DETALLE_DESCRIPCION).as(NOMBRE_AGRUPACION_POLITICA)
						.and(P_DETALLE_N_AGRUPACION_POLITICA).as(CODIGO_AGRUPACION_POLITICA)
						.and(P_DETALLE_CANDIDATO_ID).as(N_CANDIDATO)
						.and(P_DETALLE_CANDIDATO_VOTOS).as(N_TOTAL_VOTOS)
						.and(P_DETALLE_CANDIDATO_LISTA).as(N_LISTA),
				// match con mae_candidato
				Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
				Aggregation.unwind(P_MAE_CANDIDATO, true),
				Aggregation.project()
						.and(NOMBRE_AGRUPACION_POLITICA).as(NOMBRE_AGRUPACION_POLITICA)
						.and(CODIGO_AGRUPACION_POLITICA).as(CODIGO_AGRUPACION_POLITICA)
						.and(context -> new Document(CONCAT, Arrays.asList(
								P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
						))).as(NOMBRE_CANDIDATO)
						.and(MAE_CANDIDATO_DOC_IDENTIDAD).as(DNI_CANDIDATO)
						.and(N_TOTAL_VOTOS).as(TOTAL_VOTOS_VALIDOS)
						.and(N_LISTA).as(LISTA)
						.and(N_CANDIDATO).as(ID_CANDIDATO),
				Aggregation.match(criteriaFiltroAdicional),
				Aggregation.sort(Sort.Direction.DESC, TOTAL_VOTOS_VALIDOS)
		);

		AggregationResults<ParticipanteCandidatoSenadoresUnicosDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoNacionalUnico.class, ParticipanteCandidatoSenadoresUnicosDto.class);

		return results.getMappedResults();
	}

	//reporte
	public List<ParticipanteSenadoresUnicosReporteDto> buscarCandidatosGraficoAllReporte(FiltroEleccionSenadoresUnicosReporteDto filtroParticipanteDto) {

		Criteria filterCriteria = Criteria.where(TIPO_ELECCION).is(filtroParticipanteDto.getIdEleccion())
				.and(TIPO_FILTRO).is(filtroParticipanteDto.getTipoFiltro())
				.and(DETALLE_GRAFICO).is(1);

		if(filtroParticipanteDto.getIdAmbitoGeografico() != null && filtroParticipanteDto.getIdAmbitoGeografico() != 0) {
			filterCriteria.and(AMBITO_GEOGRAFICO).is(filtroParticipanteDto.getIdAmbitoGeografico());
		}
		if(filtroParticipanteDto.getUbigeoNivel1() != null && filtroParticipanteDto.getUbigeoNivel1() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_01).is(filtroParticipanteDto.getUbigeoNivel1());
		}
		if(filtroParticipanteDto.getUbigeoNivel2() != null && filtroParticipanteDto.getUbigeoNivel2() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_02).is(filtroParticipanteDto.getUbigeoNivel2());
		}
		if(filtroParticipanteDto.getUbigeoNivel3() != null && filtroParticipanteDto.getUbigeoNivel3() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_03).is(filtroParticipanteDto.getUbigeoNivel3());
		}

		// Agregación para obtener los resultados
		Aggregation aggregation = Aggregation.newAggregation(
				Aggregation.match(filterCriteria),
				Aggregation.unwind(P_DETALLE),
				Aggregation.unwind(P_DETALLE_CANDIDATO),
				Aggregation.project()

						.and(P_DETALLE_C_CODIGO).as(COD_ORG_POLITICA)
						.and(P_DETALLE_CANDIDATO_ID).as(N_CANDIDATO)
						.and(P_DETALLE_CANDIDATO_VOTOS).as(N_TOTAL_VOTOS)
						.and(P_DETALLE_CANDIDATO_LISTA).as(N_LISTA)
				// Otros campos que desees mantener
				,
				Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
				Aggregation.unwind(P_MAE_CANDIDATO, true),
				Aggregation.project()

						.and(COD_ORG_POLITICA).as(COD_ORG_POLITICA)
						.and(context -> new Document(CONCAT, Arrays.asList(
								P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
						))).as(CANDIDATO)
						.and(N_TOTAL_VOTOS).as(TOTAL_VOTOS)
						.and(N_LISTA).as(LISTA),
				Aggregation.sort(Sort.Direction.ASC, COD_ORG_POLITICA),
				Aggregation.sort(Sort.Direction.ASC, LISTA),
				Aggregation.sort(Sort.Direction.DESC, TOTAL_VOTOS)
		);

		AggregationResults<ParticipanteSenadoresUnicosReporteDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoNacionalUnico.class, ParticipanteSenadoresUnicosReporteDto.class);

		return results.getMappedResults();
	}

	public List<ParticipanteSenadoresUnicosReporteDto> buscarCandidatosAgrupacionPoliticaNombreReporte(FiltroEleccionSenadoresUnicosReporteDto filtroParticipanteDto) {

		Criteria filterCriteria = Criteria.where(TIPO_ELECCION).is(filtroParticipanteDto.getIdEleccion())
				.and(TIPO_FILTRO).is(filtroParticipanteDto.getTipoFiltro())
				.and(DETALLE_GRAFICO).is(1);

		if(filtroParticipanteDto.getIdAmbitoGeografico() != null && filtroParticipanteDto.getIdAmbitoGeografico() != 0) {
			filterCriteria.and(AMBITO_GEOGRAFICO).is(filtroParticipanteDto.getIdAmbitoGeografico());
		}
		if(filtroParticipanteDto.getUbigeoNivel1() != null && filtroParticipanteDto.getUbigeoNivel1() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_01).is(filtroParticipanteDto.getUbigeoNivel1());
		}
		if(filtroParticipanteDto.getUbigeoNivel2() != null && filtroParticipanteDto.getUbigeoNivel2() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_02).is(filtroParticipanteDto.getUbigeoNivel2());
		}
		if(filtroParticipanteDto.getUbigeoNivel3() != null && filtroParticipanteDto.getUbigeoNivel3() != 0) {
			filterCriteria.and(UBIGEO_NIVEL_03).is(filtroParticipanteDto.getUbigeoNivel3());
		}

		Criteria criteriaFiltroAdicional = Criteria.where(COD_ORG_POLITICA).is(filtroParticipanteDto.getIdOrgPolitica());


		// Agregación para obtener los resultados
		Aggregation aggregation = Aggregation.newAggregation(
				Aggregation.match(filterCriteria),
				Aggregation.unwind(P_DETALLE),
				Aggregation.unwind(P_DETALLE_CANDIDATO),
				Aggregation.project()

						.and(P_DETALLE_N_AGRUPACION_POLITICA).as(CODIGO_AGRUPACION_POLITICA)
						.and(P_DETALLE_CANDIDATO_ID).as(N_CANDIDATO)
						.and(P_DETALLE_CANDIDATO_VOTOS).as(N_TOTAL_VOTOS)
						.and(P_DETALLE_CANDIDATO_LISTA).as(N_LISTA),
				// match con mae_candidato
				Aggregation.lookup(COL_MAE_CANDIDATO, N_CANDIDATO, "_id", AS_MAE_CANDIDATO),
				Aggregation.unwind(P_MAE_CANDIDATO, true),
				Aggregation.project()
						.and(CODIGO_AGRUPACION_POLITICA).as(COD_ORG_POLITICA)
						.and(context -> new Document(CONCAT, Arrays.asList(
								P_MAE_CANDIDATO_NOMBRES, " ", P_MAE_CANDIDATO_APE_PATERNO, " ", P_MAE_CANDIDATO_APE_MATERNO
						))).as(CANDIDATO)

						.and(N_TOTAL_VOTOS).as(TOTAL_VOTOS)
						.and(N_LISTA).as(LISTA),
				Aggregation.match(criteriaFiltroAdicional),
				Aggregation.sort(Sort.Direction.DESC, TOTAL_VOTOS)
		);

		AggregationResults<ParticipanteSenadoresUnicosReporteDto> results = this.mongoOperations.aggregate(aggregation, VwPrSenadoresDistritoNacionalUnico.class, ParticipanteSenadoresUnicosReporteDto.class);

		return results.getMappedResults();
	}

}
