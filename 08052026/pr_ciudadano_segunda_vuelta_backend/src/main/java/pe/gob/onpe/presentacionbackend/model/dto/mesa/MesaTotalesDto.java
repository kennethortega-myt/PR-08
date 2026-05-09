package pe.gob.onpe.presentacionbackend.model.dto.mesa;

import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MesaTotalesDto {


    private Integer mesasInstaladas;

    private Integer mesasNoInstaladas;

    private Integer mesasPendientes;



}
