package pe.gob.onpe.presentacionbackend.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProcesoElectoralActivoResponse
{
    private Long id;
    private String nombre;
    private String acronimo;
    private Date fechaProceso;
    private int idEleccionPrincipal;
    private String tipoProcesoElectoral;
    private Boolean activoFechaProceso;
 }
