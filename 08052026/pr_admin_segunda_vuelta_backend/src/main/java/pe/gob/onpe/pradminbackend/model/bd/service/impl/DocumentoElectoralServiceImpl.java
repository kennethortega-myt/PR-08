package pe.gob.onpe.pradminbackend.model.bd.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pe.gob.onpe.pradminbackend.model.bd.documents.TabArchivo;
import pe.gob.onpe.pradminbackend.model.bd.documents.VwPrActa;
import pe.gob.onpe.pradminbackend.model.bd.repository.ActaRepository;
import pe.gob.onpe.pradminbackend.model.bd.repository.TabArchivoRepository;
import pe.gob.onpe.pradminbackend.model.bd.service.DocumentoElectoralService;
import pe.gob.onpe.pradminbackend.model.dto.ArchivoProcesamientoInternoDto;
import pe.gob.onpe.pradminbackend.model.dto.response.DocumentoElectoralDto;
import pe.gob.onpe.pradminbackend.exception.NotFoundException;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentoElectoralServiceImpl implements DocumentoElectoralService {

    private static final int TIPO_RESOLUCION = 5;

    private final ActaRepository actaRepository;
    private final TabArchivoRepository tabArchivoRepository;

    @Override
    public List<DocumentoElectoralDto> listar(String codigoMesa, Long idEleccion) {
        List<VwPrActa> actas = actaRepository.findByCodigoMesaAndIdEleccion(codigoMesa, idEleccion);

        if (actas.isEmpty()) {
            return List.of();
        }

        List<Long> idActaList = actas.stream()
                .map(VwPrActa::getId)
                .toList();

        Map<Long, String> codigoMesaPorActa = actas.stream()
                .collect(Collectors.toMap(VwPrActa::getId, VwPrActa::getCodigoMesa));

        List<TabArchivo> archivos = tabArchivoRepository.findAllByIdActaAndActivo(idActaList);

        if (archivos.isEmpty()) {
            return List.of();
        }

        List<ArchivoProcesamientoInternoDto> procesamientos = new ArrayList<>();
        for (TabArchivo archivo : archivos) {
            procesamientos.add(new ArchivoProcesamientoInternoDto(
                    archivo.getId(),
                    archivo.getIdActa(),
                    archivo.getTipo(),
                    codigoMesaPorActa.getOrDefault(archivo.getIdActa(), codigoMesa),
                    extraerExtension(archivo.getCRuta()),
                    archivo.getAudFechaCreacion()
            ));
        }

        calcularNroOrdenResoluciones(procesamientos);

        return procesamientos.stream()
                .map(p -> DocumentoElectoralDto.builder()
                        .idArchivo(p.id)
                        .codigoMesa(p.codigoMesa)
                        .idEleccion(idEleccion)
                        .nombreArchivo(generarNuevoNombre(p))
                        .build())
                .toList();
    }

    @Override
    public void desactivarArchivo(String idArchivo) {
        TabArchivo archivo = tabArchivoRepository.findById(idArchivo)
                .orElseThrow(() -> new NotFoundException("Archivo no encontrado con id: " + idArchivo));
        archivo.setActivo(0);
        tabArchivoRepository.save(archivo);
    }

    private void calcularNroOrdenResoluciones(List<ArchivoProcesamientoInternoDto> archivos) {
        Map<Long, List<ArchivoProcesamientoInternoDto>> resolucionesPorActa = archivos.stream()
                .filter(a -> a.nTipo == TIPO_RESOLUCION)
                .collect(Collectors.groupingBy(a -> a.idActa));

        resolucionesPorActa.forEach((idActa, resoluciones) -> {
            if (resoluciones.size() > 1) {
                resoluciones.sort((a, b) -> {
                    try {
                        Date fa = a.fechaCreacion;
                        Date fb = b.fechaCreacion;
                        if (fa != null && fb != null) {
                            return fa.compareTo(fb);
                        }
                    } catch (Exception e) {
                        log.error("Error ordenando resoluciones del acta {}", idActa, e);
                    }
                    return 0;
                });
                for (int i = 0; i < resoluciones.size(); i++) {
                    resoluciones.get(i).nroOrden = i + 1;
                }
            } else {
                resoluciones.getFirst().nroOrden = 1;
            }
        });

        archivos.stream()
                .filter(a -> a.nTipo != TIPO_RESOLUCION)
                .forEach(a -> a.nroOrden = 1);
    }

    private String generarNuevoNombre(ArchivoProcesamientoInternoDto p) {
        String tipoDocumento = obtenerNombreTipoDocumento(p.nTipo);
        if (p.nTipo == TIPO_RESOLUCION) {
            return String.format("%s%d",
                    tipoDocumento, p.nroOrden);
        }
        return tipoDocumento;
    }

    private String extraerExtension(String ruta) {
        if (ruta == null || !ruta.contains(".")) {
            return "";
        }
        return ruta.substring(ruta.lastIndexOf('.'));
    }

    private String obtenerNombreTipoDocumento(Integer nTipo) {
        if (nTipo == null) return "Desconocido";
        return switch (nTipo) {
            case 1 -> "Acta de escrutinio";
            case 2 -> "Acta de instalación y sufragio";
            case 3 -> "Acta de instalación";
            case 4 -> "Acta de sufragio";
            case 5 -> "Resolución";
            default -> "Desconocido";
        };
    }

}
