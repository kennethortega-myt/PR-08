package pe.gob.onpe.presentacionbackend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcesoAmbitoDto {

	private Long idProceso;
	private String nombreProceso;
	private Integer idTipoAmbito;
	private String nombreTipoAmbito;
}
