package pe.gob.onpe.presentacionbackend.model.dto.actas;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ActaAgrupacionCandidatoRes {
	private String nombreCompleto;
	private int lista;
	private long votos;
}
