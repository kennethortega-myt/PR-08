package pe.gob.onpe.presentacionbackend.model.dto.actas;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@EqualsAndHashCode
@ToString
public class ActaLocalesRequestDto {
	private Integer idEleccion;
	private Long idUbigeo;
}
