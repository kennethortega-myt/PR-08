package pe.gob.onpe.pradminbackend.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentoElectoralDto {

    private String idArchivo;
    private String codigoMesa;
    private Long idEleccion;
    private String nombreArchivo;

}
