package pe.gob.onpe.pradminbackend.model.dto;

import java.util.Date;

public class ArchivoProcesamientoInternoDto {

    public final String id;
    public final Long idActa;
    public final Integer nTipo;
    public final String codigoMesa;
    public final String extension;
    public final Date fechaCreacion;
    public int nroOrden = 1;

    public ArchivoProcesamientoInternoDto(String id, Long idActa, Integer nTipo, String codigoMesa,
                                          String extension, Date fechaCreacion) {
        this.id = id;
        this.idActa = idActa;
        this.nTipo = nTipo;
        this.codigoMesa = codigoMesa;
        this.extension = extension;
        this.fechaCreacion = fechaCreacion;
    }

}
