package pe.gob.onpe.pradminbackend.model.bd.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import pe.gob.onpe.pradminbackend.model.bd.documents.VwPrActa;

import java.util.List;

public interface ActaRepository extends MongoRepository<VwPrActa, Long> {

	@Query("{ 'codigoMesa': ?0, 'idEleccion': ?1 }")
	List<VwPrActa> findByCodigoMesaAndIdEleccion(String codigoMesa, Long idEleccion);

}