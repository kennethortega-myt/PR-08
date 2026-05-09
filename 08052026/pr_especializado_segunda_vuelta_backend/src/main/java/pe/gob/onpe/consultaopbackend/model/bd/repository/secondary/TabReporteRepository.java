package pe.gob.onpe.consultaopbackend.model.bd.repository.secondary;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabReporte;

import java.util.List;

public interface TabReporteRepository extends MongoRepository<TabReporte, String> {
	List<TabReporte> findByEstadoInAndFiltro(List<Integer> estado, String filtro );
	List<TabReporte> findByUsuarioLoginAndFiltro(String usuarioLogin, String filtro);

	Page<TabReporte> findAllByCodigoUsuarioAndEstadoNotInOrderByFechaCreacionDesc(String usuario, List<Integer> estados, Pageable pageable);
	Page<TabReporte> findAllByCodigoUsuarioAndUsuarioLoginAndEstadoNotInOrderByFechaCreacionDesc(String usuario, String usuarioLogin, List<Integer> estados, Pageable pageable);
	Page<TabReporte> findAllByCodigoUsuarioAndUsuarioLoginAndTipoEleccionAndEstadoNotInOrderByFechaCreacionDesc(String usuario, String usuarioLogin, Integer tipoEleccion, List<Integer> estados, Pageable pageable);
	Page<TabReporte> findAllByCodigoUsuarioAndUsuarioLoginAndTipoReporteAndEstadoNotInOrderByFechaCreacionDesc(String usuario, String usuarioLogin, Integer tipoReporte, List<Integer> estados, Pageable pageable);
	Page<TabReporte> findAllByCodigoUsuarioAndUsuarioLoginAndTipoEleccionAndTipoReporteAndEstadoNotInOrderByFechaCreacionDesc(String usuario, String usuarioLogin, Integer tipoEleccion, Integer tipoReporte, List<Integer> estados, Pageable pageable);
	Page<TabReporte> findAllByCodigoUsuarioAndTipoEleccionAndEstadoNotInOrderByFechaCreacionDesc(String codigoUsuario, Integer tipoEleccion, List<Integer> estadosExcluidos, Pageable pageable);

}
