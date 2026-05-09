package pe.gob.onpe.pradminbackend.rest.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.gob.onpe.pradminbackend.model.bd.service.DocumentoElectoralService;
import pe.gob.onpe.pradminbackend.model.dto.request.DesactivarArchivoRequest;
import pe.gob.onpe.pradminbackend.model.dto.response.DocumentoElectoralDto;
import pe.gob.onpe.pradminbackend.model.dto.response.GenericResponse;

import java.util.List;

@RestController
@RequestMapping("/documento-electoral")
@RequiredArgsConstructor
public class DocumentoElectoralController {

    private final DocumentoElectoralService documentoElectoralService;

    @GetMapping("/listar")
    public ResponseEntity<GenericResponse<List<DocumentoElectoralDto>>> listar(
            @RequestParam("codigoMesa") String codigoMesa,
            @RequestParam("idEleccion") Long idEleccion) {

        GenericResponse<List<DocumentoElectoralDto>> genericResponse = new GenericResponse<>();
        genericResponse.setSuccess(Boolean.TRUE);
        genericResponse.setData(documentoElectoralService.listar(codigoMesa, idEleccion));
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @PostMapping("/deshabilitar")
    public ResponseEntity<GenericResponse<Void>> desactivarArchivo(
            @RequestBody DesactivarArchivoRequest request) {

        documentoElectoralService.desactivarArchivo(request.getIdArchivo());
        GenericResponse<Void> genericResponse = new GenericResponse<>();
        genericResponse.setSuccess(Boolean.TRUE);
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

}
