package pe.gob.onpe.pradminbackend.model.bd.service;

import pe.gob.onpe.pradminbackend.model.dto.response.DocumentoElectoralDto;

import java.util.List;

public interface DocumentoElectoralService {

    List<DocumentoElectoralDto> listar(String codigoMesa, Long idEleccion);

    void desactivarArchivo(String idArchivo);

}
