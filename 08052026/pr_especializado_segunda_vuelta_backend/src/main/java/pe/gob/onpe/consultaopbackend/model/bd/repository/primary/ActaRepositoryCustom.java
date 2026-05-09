package pe.gob.onpe.consultaopbackend.model.bd.repository.primary;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;
import pe.gob.onpe.consultaopbackend.exception.InternalServerErrorException;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrActa;
import pe.gob.onpe.consultaopbackend.model.dto.actas.ActaMesaRequestDto;
import pe.gob.onpe.consultaopbackend.model.dto.actas.ActaReqDto;
import pe.gob.onpe.consultaopbackend.model.dto.actas.ActaRequestDto;
import pe.gob.onpe.consultaopbackend.model.dto.actas.ActasResponseDto;
import pe.gob.onpe.consultaopbackend.utils.ConstantesComunes;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

@Slf4j
@Repository
public class ActaRepositoryCustom {

	public static final String LINEA_TIEMPO_CODIGO_ESTADO_ACTA = "lineaTiempo.codigoEstadoActa";
	public static final String COD_ESTADO_ACTA = "codigoEstadoActa";
	public static final String CODIGO_ESTADO_ACTA = "codigoEstadoActa";
	public static final String ID_AMBITO_GEOGRAFICO = "idAmbitoGeografico";
	public static final String ID_UBIGEO = "idUbigeo";
	public static final String ID_LOCAL_VOTACION = "idLocalVotacion";
	public static final String ID_ELECCION = "idEleccion";
	public static final String ID_MESA = "idMesa";
	public static final String ESTADO_ACTA_RESOLUCION = "estadoActaResolucion";
	public static final String NUBIGEO_NIVEL_01 = "nubigeoNivel01";
	public static final String NUBIGEO_NIVEL_02 = "nubigeoNivel02";

	private MongoOperations mongoOperations;

	public ActaRepositoryCustom(MongoOperations mongoOperations) {
		super();
		this.mongoOperations = mongoOperations;
	}

	public List<ActasResponseDto> obtenerActaMesa(ActaMesaRequestDto filtro) {
		Criteria criteria = Criteria.where("codigoMesa").is(filtro.getCodigoMesa());

		Query query = Query.query(criteria);
		query.with(Sort.by(Sort.Order.asc(ID_ELECCION)));
		List<VwPrActa> lstVwPrActa = mongoOperations.find(query, VwPrActa.class);

		return lstVwPrActa.stream()
				.filter(Objects::nonNull)
				.map(vwPrActa -> ActasResponseDto.builder()
						.id(vwPrActa.getId())
						.idMesa(vwPrActa.getIdMesa())
						.codigoMesa(vwPrActa.getCodigoMesa())
						.estadoActa(vwPrActa.getEstadoActa())
						.descripcionEstadoActa(vwPrActa.getDescripcionEstadoActa())
						.idEleccion(vwPrActa.getIdEleccion())
						.idAmbitoGeografico(vwPrActa.getIdAmbitoGeografico())
						.build())
				.toList();
	}

	public List<VwPrActa> findAllParaTablaResultado(ActaReqDto filtro) {
		Criteria criteria = new Criteria();
		if (filtro.getIdEleccion() != 0) {
			criteria.and(ID_ELECCION).is(filtro.getIdEleccion());
		}
		if (null != filtro.getIdDistritoElectoral() && filtro.getIdDistritoElectoral() != 0) {
			criteria.and(ConstantesComunes.ID_DISTRITO_ELECTORAL).is(filtro.getIdDistritoElectoral());
		}
		if (filtro.getIdAmbitoGeografico() != 0) {
			criteria.and(ID_AMBITO_GEOGRAFICO).is(filtro.getIdAmbitoGeografico());
		}
		Integer nivel01 = parseUbigeoFiltro(filtro.getUbigeoNivel01());
		if (nivel01 != null) {
			criteria.and(NUBIGEO_NIVEL_01).is(nivel01);
		}
		Integer nivel02 = parseUbigeoFiltro(filtro.getUbigeoNivel02());
		if (nivel02 != null) {
			criteria.and(NUBIGEO_NIVEL_02).is(nivel02);
		}
		Integer ubigeo = parseUbigeoFiltro(filtro.getIdUbigeo());
		if (ubigeo != null) {
			criteria.and(ID_UBIGEO).is(ubigeo);
		}
		if (filtro.getCodigoLocalVotacion() != 0) {
			criteria.and(ID_LOCAL_VOTACION).is(filtro.getCodigoLocalVotacion());
		}
		if (filtro.getCodigoEstadoActa() != null) {
			criteria.and(CODIGO_ESTADO_ACTA).is(filtro.getCodigoEstadoActa());
		}

		Query query = Query.query(criteria);
		query.with(Sort.by(Sort.Order.asc(ID_MESA)));
		return mongoOperations.find(query, VwPrActa.class);
	}

	private static Integer parseUbigeoFiltro(String valor) {
		if (valor == null || valor.isBlank()) {
			return null;
		}
		try {
			int v = Integer.parseInt(valor.trim());
			return v == 0 ? null : v;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public Page<VwPrActa> findByIdEleccionAndCodigoEstadoActaAndIdAmbitoGeograficoAndNubigeoNivel01AndNubigeoNivel02AndIdUbigeoAndIdLocalVotacion(
			ActaReqDto filtro, Pageable pageable) {
		Criteria criteria = new Criteria();
		if (filtro.getIdEleccion() != 0) {
			criteria.and(ID_ELECCION).is(filtro.getIdEleccion());
		}
		if (null != filtro.getIdDistritoElectoral() && filtro.getIdDistritoElectoral() != 0) {
			criteria.and(ConstantesComunes.ID_DISTRITO_ELECTORAL).is(filtro.getIdDistritoElectoral());
		}
		if (filtro.getIdAmbitoGeografico() != 0) {
			criteria.and(ID_AMBITO_GEOGRAFICO).is(filtro.getIdAmbitoGeografico());
		}
		if (filtro.getUbigeoNivel01() != null) {
			criteria.and(NUBIGEO_NIVEL_01).is(Integer.parseInt(filtro.getUbigeoNivel01()));
		}
		if (filtro.getUbigeoNivel02() != null) {
			criteria.and(NUBIGEO_NIVEL_02).is(Integer.parseInt(filtro.getUbigeoNivel02()));
		}
		if (filtro.getIdUbigeo() != null) {
			criteria.and(ID_UBIGEO).is(Integer.parseInt(filtro.getIdUbigeo()));
		}
		if (filtro.getCodigoLocalVotacion() != 0) {
			criteria.and(ID_LOCAL_VOTACION).is(filtro.getCodigoLocalVotacion());
		}
		if (filtro.getCodigoEstadoActa() != null) {
			criteria.and(CODIGO_ESTADO_ACTA).is(filtro.getCodigoEstadoActa());
		}

		Query query = Query.query(criteria);

		long total = mongoOperations.count(query, VwPrActa.class);
		query.with(pageable);
		List<VwPrActa> lstVwPrActa = mongoOperations.find(query, VwPrActa.class);
		return new PageImpl<>(lstVwPrActa, pageable, total);
	}

	public List<VwPrActa> findByIdEleccionAndCodigoEstadoActaAndIdAmbitoGeograficoAndNubigeoNivel01AndNubigeoNivel02AndIdUbigeoAndIdLocalVotacionReporte(
			ActaRequestDto filtro) {
		Criteria criteria = new Criteria();
		if (filtro.getIdEleccion() != 0) {
			criteria.and(ID_ELECCION).is(filtro.getIdEleccion());
		}
		if (filtro.getIdAmbitoGeografico() != 0) {
			criteria.and(ID_AMBITO_GEOGRAFICO).is(filtro.getIdAmbitoGeografico());
		}
		if (filtro.getUbigeoNivel01() != null) {
			criteria.and(NUBIGEO_NIVEL_01).is(Integer.parseInt(filtro.getUbigeoNivel01()));
		}
		if (filtro.getUbigeoNivel02() != null) {
			criteria.and(NUBIGEO_NIVEL_02).is(Integer.parseInt(filtro.getUbigeoNivel02()));
		}
		if (filtro.getIdUbigeo() != null) {
			criteria.and(ID_UBIGEO).is(Integer.parseInt(filtro.getIdUbigeo()));
		}
		if (filtro.getCodigoLocalVotacion() != 0) {
			criteria.and(ID_LOCAL_VOTACION).is(filtro.getCodigoLocalVotacion());
		}

		if (filtro.getIdDistritoElectoral() != 0) {
			criteria.and(ConstantesComunes.ID_DISTRITO_ELECTORAL).is(filtro.getIdDistritoElectoral());
		}

		// SOLO ACTAS CONTABILIZADAS Y ENVIADAS AL JEE
		criteria.and(CODIGO_ESTADO_ACTA).in("C", "E");

		Query query = Query.query(criteria);

		query.with(Sort.by(
				Sort.Order.asc(ID_AMBITO_GEOGRAFICO),
				Sort.Order.asc(NUBIGEO_NIVEL_01),
				Sort.Order.asc(NUBIGEO_NIVEL_02),
				Sort.Order.asc(ID_UBIGEO),
				Sort.Order.asc(ID_MESA)));

		return mongoOperations.find(query, VwPrActa.class);
	}

	public Page<VwPrActa> obtenerPorEleccionAmbitoGeograficoUbigeoCodigoLocalVotacion(ActaRequestDto filtro,
			Pageable pageable) {
		
		Integer ubigeoNivel01 = filtro.getUbigeoNivel01() != null ? Integer.parseInt(filtro.getUbigeoNivel01()) : 0;
		Integer ubigeoNivel02 = filtro.getUbigeoNivel02() != null ? Integer.parseInt(filtro.getUbigeoNivel02()) : 0;
		Long idUbigeo = filtro.getIdUbigeo() != null ? Long.parseLong(filtro.getIdUbigeo()) : 0L;
		Long localVotacion = filtro.getCodigoLocalVotacion() != null ? filtro.getCodigoLocalVotacion() : 0L;

		Criteria baseCriteria = getCriteria(Long.valueOf(filtro.getIdEleccion()), filtro.getIdAmbitoGeografico(), 
				ubigeoNivel01, ubigeoNivel02, idUbigeo, localVotacion, filtro.getIdDistritoElectoral());

		baseCriteria.and(ConstantesComunes.ESTADO_ACTAS).nin("N", "Q", "R"); // Excluimos N, Q y ahora R (Apeladas)

		List<Criteria> andCriterios = new ArrayList<>();
		andCriterios.add(Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("E", "R"));
		if (filtro.getResueltas() != null) {
			if (Boolean.TRUE.equals(filtro.getResueltas())) {
				andCriterios.add(Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("L", "C"));
				andCriterios.add(Criteria.where(COD_ESTADO_ACTA).ne("E"));
			} else {
				// Para las enviadas al JEE (resueltas = false)
				andCriterios.add(new Criteria().orOperator(
						Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).nin("L", "C"),
						Criteria.where(COD_ESTADO_ACTA).is("E")
				));
			}
		}
		baseCriteria.andOperator(andCriterios.toArray(new Criteria[0]));

		Criteria criterioFinal = filtro.getDescripcionActaResolucion() != null
				? buildCriterioConDescripcion(baseCriteria, filtro.getDescripcionActaResolucion())
				: new Criteria().andOperator(baseCriteria);

		// Query para count (sin paginación, sin proyección)
		Query countQuery = Query.query(criterioFinal);

		// Query para find: con paginación y proyección de solo los campos necesarios
		Query findQuery = Query.query(criterioFinal);
		findQuery.fields()
				.include("id")
				.include(ID_MESA)
				.include("codigoMesa")
				.include(ID_AMBITO_GEOGRAFICO)
				.include(ID_ELECCION)
				.include("estadoActa")
				.include("estadoComputo")
				.include(CODIGO_ESTADO_ACTA)
				.include("descripcionEstadoActa");
		findQuery.with(pageable);

		log.info(
				"ActaRepositoryCustom.obtenerPorEleccionAmbitoGeograficoUbigeoCodigoLocalVotacion -> consulta paginada en BD: page={}, size={}, offset={}, sort={}, filtroDescripcionActaResolucion={}",
				pageable.getPageNumber(),
				pageable.getPageSize(),
				pageable.getOffset(),
				pageable.getSort(),
				resumirDescripcionActaResolucion(filtro.getDescripcionActaResolucion()));

		// Ejecutar count y find en paralelo para reducir latencia total
		long parallelStartedAt = System.nanoTime();
		CompletableFuture<Long> countFuture = CompletableFuture.supplyAsync(
				() -> mongoOperations.count(countQuery, VwPrActa.class));
		CompletableFuture<List<VwPrActa>> findFuture = CompletableFuture.supplyAsync(
				() -> mongoOperations.find(findQuery, VwPrActa.class));

		long total;
		List<VwPrActa> lstVwPrActa;
		try {
			CompletableFuture.allOf(countFuture, findFuture).join();
			total = countFuture.get();
			lstVwPrActa = findFuture.get();
		} catch (ExecutionException | InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new InternalServerErrorException("Error al ejecutar consulta de actas observadas en paralelo", e);
		}

		long totalDurationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - parallelStartedAt);

		log.info(
				"ActaRepositoryCustom.obtenerPorEleccionAmbitoGeograficoUbigeoCodigoLocalVotacion -> respuesta paginada desde BD: totalCoincidencias={}, registrosRetornados={}, page={}, size={}, totalPages={}, totalMs={}, paginacionEnMemoria=false",
				total,
				lstVwPrActa.size(),
				pageable.getPageNumber(),
				pageable.getPageSize(),
				calcularTotalPages(total, pageable.getPageSize()),
				totalDurationMs);

		return new PageImpl<>(lstVwPrActa, pageable, total);
	}

	private Criteria buildCriterioConDescripcion(Criteria baseCriteria, String descripcionActaResolucion) {
		List<String> todosValores = Arrays.stream(descripcionActaResolucion.trim().split(","))
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.toList();

		int indice2MAS = todosValores.indexOf("2MAS");
		boolean buscarMultiValores = indice2MAS != -1;

		log.info(
				"ActaRepositoryCustom.buildCriterioConDescripcion -> filtro descripcion resuelto en BD: tokens={}, incluye2MAS={}, totalTokens={}",
				todosValores,
				buscarMultiValores,
				todosValores.size());

		Criteria filtroCampo;

		if (!buscarMultiValores) {
			filtroCampo = Criteria.where(ESTADO_ACTA_RESOLUCION)
					.regex(String.join("|", todosValores), "i");
		} else {
			List<String> valoresIndividuales = indice2MAS > 0
					? todosValores.subList(0, indice2MAS) : Collections.emptyList();
			List<String> valoresParaCombinaciones = indice2MAS < todosValores.size() - 1
					? todosValores.subList(indice2MAS + 1, todosValores.size()) : Collections.emptyList();

			List<Criteria> orClauses = new ArrayList<>();

			if (!valoresIndividuales.isEmpty()) {
				orClauses.add(Criteria.where(ESTADO_ACTA_RESOLUCION)
						.regex(String.join("|", valoresIndividuales), "i"));
			}

			if (valoresParaCombinaciones.isEmpty()) {
				// "2MAS" solo: actas que contienen más de un estado (separados por coma)
				orClauses.add(Criteria.where(ESTADO_ACTA_RESOLUCION).regex(","));
			} else {
				orClauses.add(new Criteria().andOperator(
						Criteria.where(ESTADO_ACTA_RESOLUCION)
								.regex(String.join("|", valoresParaCombinaciones), "i"),
						Criteria.where(ESTADO_ACTA_RESOLUCION).regex(",")
				));
			}

			filtroCampo = orClauses.size() == 1
					? orClauses.get(0)
					: new Criteria().orOperator(orClauses.toArray(new Criteria[0]));
		}

		return new Criteria().andOperator(baseCriteria, filtroCampo);
	}

	private long calcularTotalPages(long total, int pageSize) {
		if (pageSize <= 0) {
			return 0;
		}
		return (total + pageSize - 1) / pageSize;
	}

	private String resumirDescripcionActaResolucion(String descripcionActaResolucion) {
		if (descripcionActaResolucion == null || descripcionActaResolucion.isBlank()) {
			return "SIN_FILTRO";
		}

		List<String> tokens = Arrays.stream(descripcionActaResolucion.trim().split(","))
				.map(String::trim)
				.filter(token -> !token.isEmpty())
				.toList();

		return tokens.isEmpty() ? "SIN_FILTRO" : String.join("|", tokens);
	}

	public Map<String, Object> findByIdEleccionAndIdAmbitoGeograficoAndNubigeoNivel01AndNubigeoNivel02AndIdUbigeoAndIdLocalVotacion(
			Long idEleccion, Integer idAmbitoGeografico, Integer nubigeoNivel01, Integer nubigeoNivel02, Long idUbigeo,
			Long idLocalVotacion, Integer idDistritoElectoral) {
		
		Criteria trueCriteria = getCriteria(idEleccion, idAmbitoGeografico, nubigeoNivel01, nubigeoNivel02, idUbigeo, idLocalVotacion, idDistritoElectoral);

		Criteria falseCriteria = getCriteria(idEleccion, idAmbitoGeografico, nubigeoNivel01, nubigeoNivel02, idUbigeo, idLocalVotacion, idDistritoElectoral);

		// 1. Lógica común base para exclusión
		trueCriteria.and(ConstantesComunes.ESTADO_ACTAS).nin("N", "Q", "R");
		falseCriteria.and(ConstantesComunes.ESTADO_ACTAS).nin("N", "Q", "R");

		// 2. Lógica para CONTABILIZADAS (True)
		List<Criteria> andTrue = new ArrayList<>();
		andTrue.add(Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("E", "R"));
		andTrue.add(Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("L", "C"));
		andTrue.add(Criteria.where(COD_ESTADO_ACTA).ne("E"));
		
		trueCriteria.andOperator(andTrue.toArray(new Criteria[0]));
		Query trueQuery = Query.query(trueCriteria);

		// 3. Lógica para ENVIADAS JEE (False)
		List<Criteria> andFalse = new ArrayList<>();
		andFalse.add(Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("E", "R"));
		andFalse.add(new Criteria().orOperator(
				Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).nin("L", "C"),
				Criteria.where(COD_ESTADO_ACTA).is("E")
		));

		falseCriteria.andOperator(andFalse.toArray(new Criteria[0]));
		Query falseQuery = Query.query(falseCriteria);

		CompletableFuture<Long> trueFuture = CompletableFuture.supplyAsync(
				() -> mongoOperations.count(trueQuery, VwPrActa.class));
		CompletableFuture<Long> falseFuture = CompletableFuture.supplyAsync(
				() -> mongoOperations.count(falseQuery, VwPrActa.class));

		long trueTotal;
		long falseTotal;
		try {
			CompletableFuture.allOf(trueFuture, falseFuture).join();
			trueTotal = trueFuture.get();
			falseTotal = falseFuture.get();
		} catch (ExecutionException | InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new InternalServerErrorException("Error al ejecutar consulta de resumen de actas observadas en paralelo", e);
		}

	    // Combine results and totals
	    Map<String, Object> resultMap = new HashMap<>();
	    resultMap.put("trueTotal", trueTotal);
	    resultMap.put("falseTotal", falseTotal);
	    return resultMap;
	}

	private static Criteria getCriteria(Long idEleccion, Integer idAmbitoGeografico, Integer nubigeoNivel01,
			Integer nubigeoNivel02, Long idUbigeo, Long idLocalVotacion, Integer idDistritoElectoral) {
		Criteria trueCriteria = new Criteria();
		if (idEleccion != 0) {
			trueCriteria.and(ID_ELECCION).is(idEleccion);
		}
		if (null != idDistritoElectoral && idDistritoElectoral != 0 && idDistritoElectoral != 30) {
			trueCriteria.and(ConstantesComunes.ID_DISTRITO_ELECTORAL).is(idDistritoElectoral);
		}
		if (null != idAmbitoGeografico && idAmbitoGeografico != 0) {
			trueCriteria.and(ID_AMBITO_GEOGRAFICO).is(idAmbitoGeografico);
		}
		if (null != nubigeoNivel01 && nubigeoNivel01 != 0) {
			trueCriteria.and(NUBIGEO_NIVEL_01).is(nubigeoNivel01);
		}
		if (null != nubigeoNivel02 && nubigeoNivel02 != 0) {
			trueCriteria.and(NUBIGEO_NIVEL_02).is(nubigeoNivel02);
		}
		if (null != idUbigeo && idUbigeo != 0) {
			trueCriteria.and(ID_UBIGEO).is(idUbigeo);
		}
		if (null != idLocalVotacion && idLocalVotacion != 0) {
			trueCriteria.and(ID_LOCAL_VOTACION).is(idLocalVotacion);
		}
		return trueCriteria;
	}

	public List<VwPrActa> obtenerPorEleccionAmbitoGeograficoUbigeoCodigoLocalVotacionReporteObservados(
			ActaRequestDto filtro) {
		
		Integer ubigeoNivel01 = filtro.getUbigeoNivel01() != null ? Integer.parseInt(filtro.getUbigeoNivel01()) : 0;
		Integer ubigeoNivel02 = filtro.getUbigeoNivel02() != null ? Integer.parseInt(filtro.getUbigeoNivel02()) : 0;
		Long idUbigeo = filtro.getIdUbigeo() != null ? Long.parseLong(filtro.getIdUbigeo()) : 0L;
		Long localVotacion = filtro.getCodigoLocalVotacion() != null ? filtro.getCodigoLocalVotacion() : 0L;

		Criteria criteria = getCriteria(Long.valueOf(filtro.getIdEleccion()), filtro.getIdAmbitoGeografico(), 
				ubigeoNivel01, ubigeoNivel02, idUbigeo, localVotacion, filtro.getIdDistritoElectoral());

		criteria.and(ConstantesComunes.ESTADO_ACTAS).nin("N", "R", "Q");

		if (filtro.getResueltas() != null) {
			if (Boolean.TRUE.equals(filtro.getResueltas())) {
				criteria.andOperator(
						Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("E", "R"),
						Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("L", "C"),
						Criteria.where(COD_ESTADO_ACTA).ne("E"));
			} else {
				criteria.orOperator(
						new Criteria().andOperator(
								Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("E", "R"),
								Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).nin("L", "C")),
						Criteria.where(COD_ESTADO_ACTA).is("E"));
			}
		} else {
			criteria.andOperator(
					Criteria.where(LINEA_TIEMPO_CODIGO_ESTADO_ACTA).in("E", "R"));
		}
		Query query = Query.query(criteria);

		query.with(Sort.by(
				Sort.Order.asc(ID_AMBITO_GEOGRAFICO),
				Sort.Order.asc(NUBIGEO_NIVEL_01),
				Sort.Order.asc(NUBIGEO_NIVEL_02),
				Sort.Order.asc(ID_UBIGEO),
				Sort.Order.asc(ID_MESA)));

		return mongoOperations.find(query, VwPrActa.class);
	}

}
