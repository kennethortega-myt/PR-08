package pe.gob.onpe.presentacionbackend.model.dto.resumengeneral;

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
public class FiltroEleccionesDto {
    private Long idProceso;
    private Integer activo;
    private Integer ubigeoNivel03;

    private Integer idAmbitoGeografico;
    private String tipoFiltro;
    private Integer ubigeoNivel01;
    private Integer ubigeoNivel02;
}
