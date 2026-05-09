package pe.gob.onpe.presentacionbackend.model.dto.actas;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@ToString
public class ActaMapaCalorRequestDto {
	private Integer idEleccion;
	private Integer idAmbitoGeografico;
	private String tipoFiltro;
	private Integer ubigeoNivel01;
	private Integer ubigeoNivel02;
	private Integer ubigeoNivel03;
	private Integer idDistritoElectoral;
	private String tipoActa;

	private Integer codigoAgrupacionPolitica;
}
