package pe.gob.onpe.consultaopbackend.model.bd.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import pe.gob.onpe.consultaopbackend.model.bd.documents.TabArchivo;
import pe.gob.onpe.consultaopbackend.model.bd.documents.VwPrActa;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabCronReporteActas;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabReporte;
import pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabReporteAutomatico;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.ActaRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.primary.TabArchivoRepository;
import pe.gob.onpe.consultaopbackend.model.bd.repository.secondary.TabReporteActasRepository;
import pe.gob.onpe.consultaopbackend.model.bd.service.ProcesamientoActasService;
import pe.gob.onpe.consultaopbackend.model.bd.service.ValidarPorcentajeService;
import pe.gob.onpe.consultaopbackend.model.dto.actas.TramaScePuestaCeroDto;
import pe.gob.onpe.consultaopbackend.model.dto.reportecron.ArchivoProcesamientoDto;
import pe.gob.onpe.consultaopbackend.model.dto.reportecron.ReporteCronResponse;
import pe.gob.onpe.consultaopbackend.model.dto.response.GenericResponse;
import pe.gob.onpe.consultaopbackend.s3.S3Service;
import pe.gob.onpe.consultaopbackend.utils.ConstantesComunes;
import pe.gob.onpe.consultaopbackend.utils.DateTimeUtil;
import pe.gob.onpe.consultaopbackend.utils.DateUtil;
import pe.gob.onpe.consultaopbackend.utils.enums.TipoEstadoProcesoEnum;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.scheduling.annotation.Async;

@Service
@Slf4j
public class ProcesamientoActasServiceImpl implements ProcesamientoActasService {

    private final TabReporteActasRepository tabProgramacionReporteRepository;
    private final TabArchivoRepository tabArchivoRepository;
    private final ActaRepository vwPrActaRepository;
    private final ValidarPorcentajeService validarPorcentajeService;

    private final MongoTemplate secondaryMongoTemplate;
    private final ValidacionCronServiceImpl validacionCronService;
    private final S3Service s3Service;

    @Value("${despliegue-nube}")
    private String despliegueNube;

    @Value("${cop.nfs.path}")
    private String COP_NFS_PATH;

    @Value("${cop.nfs.files}")
    private String COP_PATH_FILES;

    @Value("${pr.nfs.actas.origen}")
    private String RUTA_ORIGEN;

    @Value("${pr.nfs.actas.destino}")
    private String RUTA_BASE_DESTINO;

    private static final String HISTORICOS_PATH = "/historicos/";
    private static final String REGION_KEY = "region";
    private static final String KEY_SEPARATOR = "/";

    /**
     * Mapa temporal nombre-de-archivo → key S3.
     * Solo se usa en modo nube durante la ejecución de un procesamiento.
     * Se llena en descargarArchivosDesdeS3() y se consulta en filtrarYEnriquecerArchivos().
     */
    private final Map<String, String> keyS3PorNombre = new HashMap<>();

    public ProcesamientoActasServiceImpl(
            TabReporteActasRepository tabProgramacionReporteRepository,
            TabArchivoRepository tabArchivoRepository,
            ActaRepository vwPrActaRepository,
            ValidarPorcentajeService validarPorcentajeService,
            ValidacionCronServiceImpl validacionCronService,
            S3Service s3Service,
            @Qualifier("secondaryMongoTemplate") MongoTemplate secondaryMongoTemplate) {
        this.s3Service = s3Service;
        this.validacionCronService = validacionCronService;
        this.tabProgramacionReporteRepository = tabProgramacionReporteRepository;
        this.validarPorcentajeService = validarPorcentajeService;
        this.tabArchivoRepository = tabArchivoRepository;
        this.vwPrActaRepository = vwPrActaRepository;
        this.secondaryMongoTemplate = secondaryMongoTemplate;
    }

    @Override
    public ResponseEntity<ReporteCronResponse> procesarActas(String idConfiguracion) {
        GenericResponse<String> response = new GenericResponse<>();

        // 1. Obtener configuración del cron
        Optional<TabCronReporteActas> optConfig = tabProgramacionReporteRepository.findById(idConfiguracion);

        if (optConfig.isEmpty()) {
            log.error("Configuración no encontrada: {}", idConfiguracion);
            response.setSuccess(false);
            response.setMessage("Configuración no encontrada");
            return new ResponseEntity<>(
                    ReporteCronResponse.builder().response(response).build(),
                    HttpStatus.NOT_FOUND);
        }

        TabCronReporteActas config = optConfig.get();
        Double porcentajeProcesoActual = validarPorcentajeService
                .obtenerPorcentageContabilizado(config.getEleccionId());
        Double porcentajeCron = ObjectUtils.getIfNull(config.getPorcentaje(), 0.0);

        if (porcentajeCron >= porcentajeProcesoActual) {
            log.error("No procesar actas, porcentaje no cambió, porcentaje cron: {} ," +
                    " porcentaje proceso actual: {}", porcentajeCron, porcentajeProcesoActual);
            response.setSuccess(false);
            response.setMessage("Porcentaje no cambió");
            return new ResponseEntity<>(
                    ReporteCronResponse.builder().response(response).build(),
                    HttpStatus.NOT_FOUND);
        }

        // Validaciones rápidas pasadas — el procesamiento pesado se delega al método @Async.
        // El controlador debe invocar procesarActasAsync() directamente para evitar el
        // problema de auto-invocación de Spring AOP (proxy no se aplica en llamadas internas).
        response.setSuccess(true);
        response.setMessage("Procesamiento iniciado en segundo plano");
        return new ResponseEntity<>(
                ReporteCronResponse.builder().response(response).build(),
                HttpStatus.ACCEPTED);
    }

    /**
     * Procesamiento pesado ejecutado de forma asíncrona (virtual thread vía @Async).
     * Debe ser invocado directamente desde el controlador, NO desde procesarActas(),
     * para que el proxy de Spring AOP aplique el comportamiento @Async correctamente.
     */
    @Async
    @Override
    public void procesarActasAsync(String idConfiguracion) {
        // 1. Obtener configuración del cron
        Optional<TabCronReporteActas> optConfig = tabProgramacionReporteRepository.findById(idConfiguracion);

        if (optConfig.isEmpty()) {
            log.error("[Async] Configuración no encontrada: {}", idConfiguracion);
            return;
        }

        TabCronReporteActas config = optConfig.get();
        Double porcentajeProcesoActual = validarPorcentajeService
                .obtenerPorcentageContabilizado(config.getEleccionId());
        Double porcentajeCron = ObjectUtils.getIfNull(config.getPorcentaje(), 0.0);

        if (porcentajeCron >= porcentajeProcesoActual) {
            log.warn("[Async] Porcentaje no cambió, abortando procesamiento. cron={} actual={}",
                    porcentajeCron, porcentajeProcesoActual);
            return;
        }

        try {
            log.info("=== [Async] INICIANDO PROCESAMIENTO DE ACTAS ===");
            log.info("[Async] ID Configuración: {}", idConfiguracion);

            // Pone en curso el estado de ejecucion del cron
            validacionCronService.actualizarEstadoReporteActasCronEjecucion(config,
                    TipoEstadoProcesoEnum.EN_CURSO);

            if (config.getEstado() == 0) {
                log.warn("[Async] Configuración deshabilitada");
                validacionCronService.actualizarEstadoReporteActasCronEjecucion(config,
                        TipoEstadoProcesoEnum.PENDIENTE);
                return;
            }

            Long tipoEleccion = config.getEleccionId().longValue();
            String nombreEleccion = config.getEleccion();
            log.info("[Async] Tipo de elección: {} ({})", tipoEleccion, nombreEleccion);

            boolean esNube = Boolean.TRUE.equals(Boolean.valueOf(despliegueNube));
            Path directorioBase;

            if (esNube) {
                directorioBase = Files.createTempDirectory("procesamiento_actas_");
                log.info("[Async] Directorio temporal creado: {}", directorioBase);
            } else {
                directorioBase = Paths.get(COP_NFS_PATH, COP_PATH_FILES, RUTA_BASE_DESTINO);
                Files.createDirectories(directorioBase);
            }

            // 2. Ejecutar procesamiento
            Map<String, String> zipsGenerados = ejecutarProcesamiento(tipoEleccion, directorioBase);
            log.info("[Async] Procesamiento completado. ZIPs generados: {}", zipsGenerados.size());

            // 3. Actualizar porcentaje acta cron
            config.setPorcentaje(porcentajeProcesoActual);
            tabProgramacionReporteRepository.save(config);

            log.info("=== [Async] PROCESAMIENTO COMPLETADO EXITOSAMENTE ===");
            validacionCronService.actualizarEstadoReporteActasCronEjecucion(config,
                    TipoEstadoProcesoEnum.PENDIENTE);

            if (esNube) {
                FileUtils.deleteDirectory(directorioBase.toFile());
                log.info("[Async] Directorio temporal eliminado");
            }

        } catch (Exception e) {
            log.error("[Async] Error en procesamiento de actas", e);
            validacionCronService.actualizarEstadoReporteActasCronEjecucion(config,
                    TipoEstadoProcesoEnum.ERROR);
        }
    }

    private Map<String, String> ejecutarProcesamiento(Long tipoEleccion, Path directorioBase) throws IOException {

        boolean esNube = Boolean.TRUE.equals(Boolean.valueOf(despliegueNube));

        // PASO 1: Leer archivos de origen
        // - Nube:      lista las keys de S3 sin descargar a disco
        // - On-premise: lee los archivos desde el NFS
        log.info("PASO 1: Leyendo archivos de {}", esNube ? "S3 (listado sin descarga)" : RUTA_ORIGEN);
        List<File> archivosOrigen = leerArchivosOrigen(directorioBase);
        log.info("Archivos encontrados en origen: {}", archivosOrigen.size());

        // PASO 2: Filtrar y enriquecer archivos (consulta BD, no toca contenido de archivos)
        log.info("PASO 2: Filtrando archivos por tipo de elección {}", tipoEleccion);
        List<ArchivoProcesamientoDto> archivosFiltrados = filtrarYEnriquecerArchivos(archivosOrigen, tipoEleccion);
        log.info("Archivos filtrados para procesamiento: {}", archivosFiltrados.size());

        if (archivosFiltrados.isEmpty()) {
            log.warn("No hay archivos para procesar");
            return Collections.emptyMap();
        }

        // PASO 3: Calcular nroOrden para resoluciones
        log.info("PASO 3: Calculando nroOrden para resoluciones");
        calcularNroOrdenResoluciones(archivosFiltrados);

        // PASO 4: Generar nuevos nombres
        log.info("PASO 4: Generando nuevos nombres de archivos");
        generarNuevosNombres(archivosFiltrados, tipoEleccion);

        // PASO 5-8: Bifurcación nube vs on-premise
        Map<String, List<ArchivoProcesamientoDto>> archivosPorRegion = agruparPorRegion(archivosFiltrados);
        log.info("Regiones encontradas: {}", archivosPorRegion.keySet());

        Map<String, String> zipsGenerados = new HashMap<>();

        if (esNube) {
            log.info("PASO 5-8 (NUBE): Generando y subiendo ZIPs por región en streaming");
            generarYSubirZipsPorRegionStream(archivosPorRegion, tipoEleccion);
            String carpetaTipoEleccion = obtenerNombreCarpetaTipoEleccion(tipoEleccion);
            for (String region : archivosPorRegion.keySet()) {
                zipsGenerados.put(region, carpetaTipoEleccion + KEY_SEPARATOR + region);
            }
        } else {
            log.info("PASO 5: Copiando y renombrando archivos");
            copiarYRenombrarArchivos(archivosFiltrados, tipoEleccion, directorioBase);

            log.info("PASO 6: Agrupando archivos por región (ya agrupados)");

            log.info("PASO 7: Moviendo archivos a carpetas de región");
            moverArchivosARegiones(archivosPorRegion, tipoEleccion, directorioBase);

            log.info("PASO 8: Generando ZIPs por región");
            zipsGenerados = generarZipsPorRegion(archivosPorRegion, tipoEleccion, directorioBase);
        }

        log.info("ZIPs generados: {}", zipsGenerados.size());
        zipsGenerados.forEach((region, ruta) -> log.info("  - {}: {}", region, ruta));

        return zipsGenerados;
    }

    private List<File> leerArchivosOrigen(Path directorioBase) {
        if (Boolean.TRUE.equals(Boolean.valueOf(despliegueNube))) {
            return descargarArchivosDesdeS3(directorioBase);
        } else {

            File directorio = new File(RUTA_ORIGEN);

            if (!directorio.exists() || !directorio.isDirectory()) {
                log.error("Directorio no existe o no es válido: {}", RUTA_ORIGEN);
                return Collections.emptyList();
            }

            File[] archivos = directorio.listFiles(File::isFile);

            if (archivos == null || archivos.length == 0) {
                log.warn("No hay archivos en el directorio origen");
                return Collections.emptyList();
            }

            return Arrays.asList(archivos);
        }
    }

    private List<File> descargarArchivosDesdeS3(Path directorioBase) {
        List<File> archivos = new ArrayList<>();
        keyS3PorNombre.clear();
        try {
            List<String> claves = s3Service.listarObjetosBucketActas();
            for (String clave : claves) {
                String nombreArchivo = clave.substring(clave.lastIndexOf('/') + 1);
                if (nombreArchivo.isEmpty()) continue;
                Path destino = directorioBase.resolve(nombreArchivo);
                archivos.add(destino.toFile());
                keyS3PorNombre.put(nombreArchivo, clave);
            }
            log.info("Total archivos listados de S3: {}", archivos.size());
        } catch (Exception e) {
            log.error("Error listando archivos de S3", e);
        }
        return archivos;
    }

    public List<TabArchivo> getArchivoBycGuid(String cGuid) {

        List<TabArchivo> resultados = this.tabArchivoRepository.findBycGuid(cGuid);

        if (resultados == null || resultados.isEmpty()) {
            log.warn("No se encontraron archivos con cGuid: {}", cGuid);
            return Collections.emptyList();
        }
        log.info("Resultados encontrados: " + resultados.size());
        return resultados;

    }

    private List<ArchivoProcesamientoDto> filtrarYEnriquecerArchivos(
            List<File> archivos, Long tipoEleccion) {

        List<ArchivoProcesamientoDto> resultado = new ArrayList<>();
        boolean esNube = Boolean.TRUE.equals(Boolean.valueOf(despliegueNube));

        for (File archivo : archivos) {
            try {
                // Extraer GUID del nombre del archivo (sin extensión)
                String nombreArchivo = archivo.getName();
                String cGuid = extraerGuid(nombreArchivo);
                String extension = extraerExtension(nombreArchivo);

                // Buscar en tab_archivo
                List<TabArchivo> optTabArchivo = getArchivoBycGuid(cGuid); // tabArchivoRepository.findBycGuid(cGuid)

                optTabArchivo.forEach(tabArchivo -> {
                    Long nIdActa = tabArchivo.getIdActa();
                    Integer nTipo = tabArchivo.getTipo();

                    // Buscar en vw_pr_acta
                    Optional<VwPrActa> optVwPrActa = vwPrActaRepository.findById(nIdActa);
                    VwPrActa vwPrActa = optVwPrActa.get();

                    // Filtrar por tipo de elección
                    if (vwPrActa.getIdEleccion().equals(tipoEleccion)) {
                        // Crear DTO
                        ArchivoProcesamientoDto dto = ArchivoProcesamientoDto.builder()
                                .archivoOriginal(archivo)
                                .cGuid(cGuid)
                                .extension(extension)
                                .nIdActa(nIdActa)
                                .nTipo(nTipo)
                                .nEleccion(vwPrActa.getIdEleccion())
                                .cCodigoMesa(vwPrActa.getCodigoMesa())
                                .cUbigeoNivel01(vwPrActa.getUbigeoNombreNivel01())
                                // En modo nube asignamos la key S3 para streaming posterior
                                .keyS3(esNube ? keyS3PorNombre.get(nombreArchivo) : null)
                                .build();

                        resultado.add(dto);
                    }
                });

            } catch (Exception e) {
                log.error("Error procesando archivo: {}", archivo.getName(), e);
            }
        }

        return resultado;
    }

    private String extraerGuid(String nombreArchivo) {
        int lastDot = nombreArchivo.lastIndexOf('.');
        if (lastDot > 0) {
            return nombreArchivo.substring(0, lastDot);
        }
        return nombreArchivo;
    }

    private String extraerExtension(String nombreArchivo) {
        int lastDot = nombreArchivo.lastIndexOf('.');
        if (lastDot > 0) {
            return nombreArchivo.substring(lastDot); // Incluye el punto
        }
        return "";
    }

    private void calcularNroOrdenResoluciones(List<ArchivoProcesamientoDto> archivos) {
        // Agrupar por nIdActa solo las resoluciones
        Map<Long, List<ArchivoProcesamientoDto>> resolucionesPorActa = archivos.stream()
                .filter(a -> a.getNTipo() == 5) // Solo resoluciones
                .collect(Collectors.groupingBy(ArchivoProcesamientoDto::getNIdActa));

        // Para cada grupo, ordenar por fecha y asignar nroOrden
        resolucionesPorActa.forEach((nIdActa, resoluciones) -> {
            if (resoluciones.size() > 1) {
                // Ordenar por fecha de creación
                resoluciones.sort((a, b) -> {
                    try {
                        TabArchivo ta1 = getArchivoBycGuid(a.getCGuid()).getFirst();
                        TabArchivo ta2 = getArchivoBycGuid(b.getCGuid()).getFirst();

                        if (ta1 != null && ta2 != null) {
                            return ta1.getDAudFechaCreacion().compareTo(ta2.getDAudFechaCreacion());
                        }
                    } catch (Exception e) {
                        log.error("Error ordenando resoluciones", e);
                    }
                    return 0;
                });

                // Asignar nroOrden secuencial
                for (int i = 0; i < resoluciones.size(); i++) {
                    resoluciones.get(i).setNroOrden(i + 1);
                }

                log.debug("Acta {} tiene {} resoluciones", nIdActa, resoluciones.size());
            } else {
                resoluciones.getFirst().setNroOrden(1);
            }
        });

        // Para no resoluciones, nroOrden = 1
        archivos.stream()
                .filter(a -> a.getNTipo() != 5)
                .forEach(a -> a.setNroOrden(1));
    }

    private void generarNuevosNombres(
            List<ArchivoProcesamientoDto> archivos,
            Long tipoEleccion) {
        String tipoEleccionStr = obtenerNombreTipoEleccion(tipoEleccion);

        for (ArchivoProcesamientoDto archivo : archivos) {
            String tipoDocumento = obtenerNombreTipoDocumento(archivo.getNTipo());
            String nuevoNombre = String.format("%s-%s-%s%s",
                    archivo.getCCodigoMesa(),
                    tipoDocumento,
                    tipoEleccionStr,
                    archivo.getExtension());

            if (archivo.getNTipo() == 5) {
                nuevoNombre = String.format("%s-%s%d-%s%s",
                        archivo.getCCodigoMesa(),
                        tipoDocumento,
                        archivo.getNroOrden(),
                        tipoEleccionStr,
                        archivo.getExtension());
            }

            archivo.setNuevoNombre(nuevoNombre);
            log.debug("Renombrado: {} -> {}", archivo.getArchivoOriginal().getName(), nuevoNombre);
        }
    }

    private String obtenerNombreTipoDocumento(Integer nTipo) {
        return switch (nTipo) {
            case 1 -> "ActaEscrutinio";
            case 2 -> "ActaInstalacionSufragio";
            case 3 -> "ActaInstalacion";
            case 4 -> "ActaSufragio";
            case 5 -> "Resolucion";
            default -> ConstantesComunes.DESCONOCIDO;
        };
    }

    private String obtenerNombreTipoEleccion(Long nEleccion) {

        if (nEleccion == null) {
            return ConstantesComunes.DESCONOCIDO;
        } else {
            return switch (nEleccion.intValue()) {
                case 10 -> "Presidencial";
                case 12 -> "ParlamentoAndino";
                case 13 -> "Diputados";
                case 14 -> "SenadoresDEM";
                case 15 -> "SenadoresDEU";
                default -> ConstantesComunes.DESCONOCIDO;
            };
        }

    }

    private String obtenerNombreCarpetaTipoEleccion(Long nEleccion) {
        if (nEleccion == null) {
            return ConstantesComunes.DESCONOCIDO;
        } else {
            return switch (nEleccion.intValue()) {
                case 10 -> "Presidencial";
                case 12 -> "Parlamento_andino";
                case 13 -> "Diputados";
                case 14 -> "Senadores_dem";
                case 15 -> "Senadores_deu";
                default -> ConstantesComunes.DESCONOCIDO;
            };
        }
    }

    private void copiarYRenombrarArchivos(List<ArchivoProcesamientoDto> archivos, Long tipoEleccion, Path directorioBase) throws IOException {

        String carpetaTipoEleccion = obtenerNombreCarpetaTipoEleccion(tipoEleccion);
        Path rutaDestino = directorioBase.resolve(carpetaTipoEleccion);

        // Crear carpeta si no existe
        Files.createDirectories(rutaDestino);

        int copiados = 0;
        int errores = 0;

        for (ArchivoProcesamientoDto archivo : archivos) {
            try {
                Path origen = archivo.getArchivoOriginal().toPath();
                Path destino = rutaDestino.resolve(archivo.getNuevoNombre());

                Files.copy(origen, destino, StandardCopyOption.REPLACE_EXISTING);
                copiados++;

            } catch (IOException e) {
                log.error("Error copiando archivo: {}", archivo.getArchivoOriginal().getName(), e);
                errores++;
            }
        }

        log.info("Archivos copiados: {} | Errores: {}", copiados, errores);
    }

    private Map<String, List<ArchivoProcesamientoDto>> agruparPorRegion(
            List<ArchivoProcesamientoDto> archivos) {

        return archivos.stream()
                .collect(Collectors.groupingBy(ArchivoProcesamientoDto::getCUbigeoNivel01));
    }

    private void moverArchivosARegiones(
            Map<String, List<ArchivoProcesamientoDto>> archivosPorRegion,
            Long tipoEleccion,
            Path directorioBase) throws IOException {

        String carpetaTipoEleccion = obtenerNombreCarpetaTipoEleccion(tipoEleccion);
        Path rutaBase = directorioBase.resolve(carpetaTipoEleccion);

        for (Map.Entry<String, List<ArchivoProcesamientoDto>> entry : archivosPorRegion.entrySet()) {
            String region = entry.getKey();
            List<ArchivoProcesamientoDto> archivos = entry.getValue();

            // Crear carpeta de región
            Path rutaRegion = rutaBase.resolve(region);
            Files.createDirectories(rutaRegion);

            Path rutaActasyResoluciones = rutaRegion.resolve("ActasyResoluciones");
            Files.createDirectories(rutaActasyResoluciones);

            log.info("Carpeta ActasyResoluciones creada: {}", rutaActasyResoluciones);

            // Mover archivos
            for (ArchivoProcesamientoDto archivo : archivos) {
                try {
                    Path origen = rutaBase.resolve(archivo.getNuevoNombre());
                    Path destino = rutaActasyResoluciones.resolve(archivo.getNuevoNombre());
                    Files.move(origen, destino, StandardCopyOption.REPLACE_EXISTING);

                } catch (IOException e) {
                    log.error("Error moviendo archivo a región: {}", archivo.getNuevoNombre(), e);
                }
            }

            log.info("Región {}: {} archivos", region, archivos.size());
        }
    }

    private Map<String, String> generarZipsPorRegion(
            Map<String, List<ArchivoProcesamientoDto>> archivosPorRegion,
            Long tipoEleccion,
            Path directorioBase) throws IOException {

        Map<String, String> zipsGenerados = new HashMap<>();
        String carpetaTipoEleccion = obtenerNombreCarpetaTipoEleccion(tipoEleccion);
        Path rutaBase = directorioBase.resolve(carpetaTipoEleccion);

        for (Map.Entry<String, List<ArchivoProcesamientoDto>> entry : archivosPorRegion.entrySet()) {
            String region = entry.getKey();
            Path rutaRegion = rutaBase.resolve(region);
            String nombreZip = carpetaTipoEleccion + "_" + region + ".zip";
            Path rutaZip = rutaRegion.resolve(nombreZip);

            // Eliminar ZIP anterior si existe
            eliminarZipAnterior(rutaZip);

            // Crear ZIP
            try (FileOutputStream fos = new FileOutputStream(rutaZip.toFile());
                    ZipOutputStream zos = new ZipOutputStream(fos)) {

                Path rutaActasyResoluciones = rutaRegion.resolve("ActasyResoluciones");
                File carpetaActasyResoluciones = rutaActasyResoluciones.toFile();

                // Verificar que la carpeta existe
                if (!carpetaActasyResoluciones.exists() || !carpetaActasyResoluciones.isDirectory()) {
                    log.warn("Carpeta ActasyResoluciones no existe para región: {}", region);
                    continue;
                }

                File[] archivos = carpetaActasyResoluciones.listFiles((dir, name) -> {
                    File file = new File(dir, name);
                    return file.isFile() && !name.endsWith(".zip");
                });

                escribirArchivosEnZip(archivos, zos);

                zipsGenerados.put(region, rutaZip.toString());
                log.info("ZIP generado: {}", rutaZip);

                if (Boolean.TRUE.equals(Boolean.valueOf(despliegueNube))) {
                    subirZipAS3(rutaZip.toFile(), carpetaTipoEleccion, region);
                }
            }

            // DUPLICAR ZIP CON TIMESTAMP
            duplicarZipConTimestamp(rutaZip.toString(), carpetaTipoEleccion, region, directorioBase);
        }

        return zipsGenerados;
    }

    private void escribirArchivosEnZip(File[] archivos, ZipOutputStream zos) throws IOException {
        if (archivos != null) {
            for (File archivo : archivos) {
                try (FileInputStream fis = new FileInputStream(archivo)) {
                    ZipEntry zipEntry = new ZipEntry(archivo.getName());
                    zos.putNextEntry(zipEntry);

                    byte[] buffer = new byte[8192];
                    int length;
                    while ((length = fis.read(buffer)) > 0) {
                        zos.write(buffer, 0, length);
                    }
                    zos.closeEntry();
                }
            }
        }
    }

    /**
     * MODO NUBE: Genera y sube los ZIPs de cada región en streaming directo S3 → ZIP → S3.
     * No escribe ningún archivo al disco local.
     * Por cada región se realizan dos subidas:
     *   1. ZIP principal (key: tipoEleccion/region/nombre.zip)
     *   2. ZIP histórico con timestamp (key: tipoEleccion/region/historicos/nombre_timestamp.zip)
     */
    private void generarYSubirZipsPorRegionStream(
            Map<String, List<ArchivoProcesamientoDto>> archivosPorRegion,
            Long tipoEleccion) {

        String carpetaTipoEleccion = obtenerNombreCarpetaTipoEleccion(tipoEleccion);
        // Quitar slash inicial de RUTA_BASE_DESTINO para construir la key S3 limpia
        String rutaBase = RUTA_BASE_DESTINO.startsWith("/")
                ? RUTA_BASE_DESTINO.substring(1)
                : RUTA_BASE_DESTINO;

        for (Map.Entry<String, List<ArchivoProcesamientoDto>> entry : archivosPorRegion.entrySet()) {
            String region = entry.getKey();
            List<ArchivoProcesamientoDto> archivos = entry.getValue();
            String nombreZip = carpetaTipoEleccion + "_" + region + ".zip";

            // --- ZIP principal ---
            String keyPrincipal = rutaBase + KEY_SEPARATOR + carpetaTipoEleccion + KEY_SEPARATOR + region + KEY_SEPARATOR + nombreZip;
            log.info("Iniciando streaming ZIP principal para región {}: {}", region, keyPrincipal);
            subirZipRegionStream(archivos, keyPrincipal, region);
            log.info("ZIP principal procesado para región {}", region);

            // --- ZIP histórico con timestamp ---
            String timestamp = DateUtil.getFechaActual("ddMMyyyy_HHmmss");
            String nombreZipHistorico = carpetaTipoEleccion + "_" + region + "_" + timestamp + ".zip";
            String keyHistorico = rutaBase + KEY_SEPARATOR + carpetaTipoEleccion + KEY_SEPARATOR + region + HISTORICOS_PATH + nombreZipHistorico;
            log.info("Iniciando streaming ZIP histórico para región {}: {}", region, keyHistorico);
            subirZipRegionStream(archivos, keyHistorico, region);
            log.info("ZIP histórico procesado para región {}", region);
        }
    }

    /**
     * Genera un ZIP en memoria (streaming) con los archivos de la región
     * y lo sube directamente a S3 sin pasar por disco.
     *
     * Usa un virtual thread (Java 21) como escritor que comprime y escribe al pipe,
     * mientras el hilo principal lee del pipe y hace el multipart upload a S3.
     *
     * @param archivos Lista de archivos (DTOs con keyS3) de la región
     * @param keyS3    Clave destino en S3
     * @param region   Nombre de la región (solo para logging)
     */
    private void subirZipRegionStream(List<ArchivoProcesamientoDto> archivos, String keyS3, String region) {
        try {
            PipedOutputStream pos = new PipedOutputStream();
            PipedInputStream pis = new PipedInputStream(pos, 4 * 1024 * 1024); // buffer 4 MB

            // Virtual thread escritor: descarga cada acta desde S3 y la escribe al ZIP
            Thread escritor = Thread.ofVirtual().start(() -> {
                try (ZipOutputStream zos = new ZipOutputStream(pos)) {
                    for (ArchivoProcesamientoDto dto : archivos) {
                        if (dto.getKeyS3() == null) {
                            log.warn("keyS3 nulo para archivo {}, se omite del ZIP", dto.getCGuid());
                            continue;
                        }
                        try (InputStream is = s3Service.getInputStreamObjetoBucketActas(dto.getKeyS3())) {
                            zos.putNextEntry(new ZipEntry(dto.getNuevoNombre()));
                            is.transferTo(zos);
                            zos.closeEntry();
                            log.debug("Archivo añadido al ZIP stream: {}", dto.getNuevoNombre());
                        } catch (Exception e) {
                            log.error("Error añadiendo archivo {} al ZIP stream de región {}: {}",
                                    dto.getNuevoNombre(), region, e.getMessage(), e);
                        }
                    }
                } catch (IOException e) {
                    log.error("Error cerrando ZipOutputStream para región {}: {}", region, e.getMessage(), e);
                }
            });

            // Hilo principal lector: sube a S3 desde el PipedInputStream
            // subirZipStreamAS3 ya captura y loguea cualquier excepción internamente
            s3Service.subirZipStreamAS3(keyS3, pis);
            escritor.join();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Hilo interrumpido durante streaming ZIP para región {}, key {}: {}", region, keyS3, e.getMessage(), e);
        } catch (Exception e) {
            log.error("Error en streaming ZIP para región {}, key {}: {}", region, keyS3, e.getMessage(), e);
        }
    }

    private void subirZipAS3(File zipFile, String tipoEleccion, String region) {
        String key = tipoEleccion + KEY_SEPARATOR + region + KEY_SEPARATOR + zipFile.getName();
        try {
            s3Service.subirArchivoBucketReporte(key, zipFile);
            log.info("ZIP subido a S3: {}", key);
        } catch (Exception e) {
            log.error("Error subiendo ZIP a S3: {}", key, e);
        }
    }

    private void eliminarZipAnterior(Path rutaZip) {
        try {
            boolean eliminado = Files.deleteIfExists(rutaZip);
            if (eliminado) {
                log.info("ZIP eliminado: {}", rutaZip);
            }
        } catch (IOException e) {
            log.error("No se pudo eliminar el ZIP: {} - Error: {}", rutaZip, e.getMessage());
        }
    }

    @Override
    public Map<String, List<Map<String, String>>> listarZipsDisponibles(String tipoEleccionFiltro) {

        log.info("=== LISTANDO ZIPS DISPONIBLES ===");
        log.info("Tipo de elección filtro: {}", tipoEleccionFiltro != null ? tipoEleccionFiltro : "TODOS");
        log.info("Ruta base: {}", COP_NFS_PATH.concat(COP_PATH_FILES).concat(RUTA_BASE_DESTINO));

        boolean esNube = Boolean.TRUE.equals(Boolean.valueOf(despliegueNube));

        Map<String, List<Map<String, String>>> resultado = new LinkedHashMap<>();

        try {
            if (esNube) {
                log.info("Modo NUBE: consultando bucket de reportes");
                listarZipsDesdeS3(resultado, tipoEleccionFiltro);
            }else {
                procesarDirectorioNfs(tipoEleccionFiltro, resultado);
            }
            log.info("=== TOTAL: {} tipos de elección con ZIPs ===", resultado.size());

        } catch (Exception e) {
            log.error("Error al listar ZIPs disponibles: {}", e.getMessage(), e);
        }

        return resultado;
    }

    private void procesarDirectorioNfs(String tipoEleccionFiltro, Map<String, List<Map<String, String>>> resultado) {
        File directorioBase = new File(COP_NFS_PATH.concat(COP_PATH_FILES).concat(RUTA_BASE_DESTINO));

        validarDirectorioBase(directorioBase, resultado);

        // Obtener carpetas de tipos de elección
        File[] carpetasTipoEleccion = directorioBase.listFiles(File::isDirectory);

        if (carpetasTipoEleccion == null || carpetasTipoEleccion.length == 0) {
            log.warn("No se encontraron carpetas de tipos de elección en: {}",
                    COP_NFS_PATH.concat(COP_PATH_FILES).concat(RUTA_BASE_DESTINO));
            return;
        }

        // Filtrar por tipo de elección si se especificó
        List<File> carpetasFiltradas = Arrays.stream(carpetasTipoEleccion)
                .filter(carpeta -> {
                    if (StringUtils.isEmpty(tipoEleccionFiltro)) {
                        return true; // Sin filtro, incluir todas
                    }
                    return carpeta.getName().equalsIgnoreCase(tipoEleccionFiltro);
                })
                .toList();

        log.info("Carpetas de tipos de elección encontradas: {}", carpetasFiltradas.size());

        // Procesar cada tipo de elección
        for (File carpetaTipoEleccion : carpetasFiltradas) {
            procesarCarpetaTipoEleccion(carpetaTipoEleccion, resultado);
        }
    }

    private void procesarCarpetaTipoEleccion(File carpetaTipoEleccion, Map<String, List<Map<String, String>>> resultado) {
        String tipoEleccion = carpetaTipoEleccion.getName();
        List<Map<String, String>> zipsDelTipo = new ArrayList<>();

        log.info("Procesando tipo de elección: {}", tipoEleccion);

        // Obtener carpetas de regiones
        File[] carpetasRegion = carpetaTipoEleccion.listFiles(File::isDirectory);

        if (carpetasRegion == null || carpetasRegion.length == 0) {
            log.warn("No se encontraron carpetas de regiones en: {}", carpetaTipoEleccion.getAbsolutePath());
            return;
        }

        // Procesar cada región
        for (File carpetaRegion : carpetasRegion) {
            procesarCarpetaRegion(carpetaRegion, tipoEleccion, zipsDelTipo);
        }

        // Agregar al resultado solo si hay ZIPs
        if (!zipsDelTipo.isEmpty()) {
            resultado.put(tipoEleccion, zipsDelTipo);
            log.info("Tipo de elección '{}': {} ZIPs encontrados", tipoEleccion, zipsDelTipo.size());
        }
    }

    private void procesarCarpetaRegion(File carpetaRegion, String tipoEleccion, List<Map<String, String>> zipsDelTipo) {
        String region = carpetaRegion.getName();

        // Buscar el archivo ZIP en la carpeta de la región
        String nombreZip = tipoEleccion + "_" + region + ".zip";
        File archivoZip = new File(carpetaRegion, nombreZip);

        if (archivoZip.exists() && archivoZip.isFile()) {
            Map<String, String> infoZip = new LinkedHashMap<>();
            infoZip.put("tipoEleccion", tipoEleccion);
            infoZip.put(REGION_KEY, region);
            infoZip.put("nombreArchivo", nombreZip);
            infoZip.put("ruta", archivoZip.getAbsolutePath());
            infoZip.put("tamanio", formatearTamanio(archivoZip.length()));
            infoZip.put("fechaModificacion",
                    DateTimeUtil.dateToHoraFormatPR(new Date(archivoZip.lastModified())));
            infoZip.put("urlDescarga",
                    "/procesamientoActas/descargarZip?tipoEleccion=" + tipoEleccion + "&region=" + region);

            zipsDelTipo.add(infoZip);

            log.debug("ZIP encontrado: {} - {} ({} bytes)", tipoEleccion, region, archivoZip.length());
        } else {
            log.debug("ZIP no encontrado: {}", archivoZip.getAbsolutePath());
        }
    }

    private void listarZipsDesdeS3(Map<String, List<Map<String, String>>> resultado, String tipoEleccionFiltro) {
        try {
            List<String> objetos = s3Service.listarObjetosBucketReporte();

            // Agrupar por tipo de elección y región
            Map<String, List<Map<String, String>>> zipsPorTipo = new HashMap<>();

            for (String key : objetos) {
                if (!key.endsWith(".zip") || key.contains(HISTORICOS_PATH)) {
                    continue;
                }

                String relativePath = key.substring((COP_NFS_PATH + COP_PATH_FILES + KEY_SEPARATOR).length());

                String[] partes = relativePath.split(KEY_SEPARATOR);
                if (partes.length < 3) continue;

                String tipoEleccion = partes[0];
                String region = partes[1];
                String nombreArchivo = partes[2];

                if (StringUtils.isNotEmpty(tipoEleccionFiltro) && !tipoEleccion.equalsIgnoreCase(tipoEleccionFiltro)) {
                    continue;
                }

                Map<String, String> infoZip = new LinkedHashMap<>();
                infoZip.put("tipoEleccion", tipoEleccion);
                infoZip.put(REGION_KEY, region);
                infoZip.put("nombreArchivo", nombreArchivo);
                infoZip.put("ruta", key);
                infoZip.put("tamanio", formatearTamanio(s3Service.obtenerTamanioObjeto(key)));
                infoZip.put("fechaModificacion", DateTimeUtil.dateToHoraFormatPR(s3Service.obtenerFechaModificacion(key)));
                infoZip.put("urlDescarga", "/procesamientoActas/descargarZip?tipoEleccion=" + tipoEleccion + "&region=" + region);

                zipsPorTipo.computeIfAbsent(tipoEleccion, k -> new ArrayList<>()).add(infoZip);
            }

            zipsPorTipo.forEach((tipo, lista) -> {
                lista.sort(Comparator.comparing(m -> m.get(REGION_KEY)));
                resultado.put(tipo, lista);
            });

        } catch (Exception e) {
            log.error("Error listando desde S3", e);
        }
    }

    private Map<String, List<Map<String, String>>> validarDirectorioBase(
            File directorioBase,
            Map<String, List<Map<String, String>>> resultado) {

        if (!directorioBase.exists() || !directorioBase.isDirectory()) {
            throw new IllegalStateException(
                    "Directorio base no existe o no es válido: " + directorioBase.getAbsolutePath());
        }
        return resultado;
    }

    @Override
    public Resource obtenerZipParaDescarga(String tipoEleccion, String region) {

        log.info("Obteniendo ZIP para descarga: {} - {}", tipoEleccion, region);

        try {
            // Construir ruta del archivo ZIP
            Path rutaZip = Paths.get(COP_NFS_PATH.concat(COP_PATH_FILES).concat(RUTA_BASE_DESTINO), tipoEleccion,
                    region, tipoEleccion + "_" + region + ".zip");
            File archivoZip = rutaZip.toFile();

            if (!archivoZip.exists() || !archivoZip.isFile()) {
                log.warn("Archivo ZIP no encontrado: {}", rutaZip);
                return null;
            }

            log.info("Archivo ZIP encontrado: {} ({} bytes)", rutaZip, archivoZip.length());

            return new FileSystemResource(archivoZip);

        } catch (Exception e) {
            log.error("Error al obtener ZIP para descarga: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Formatea el tamaño del archivo en formato legible
     */
    private String formatearTamanio(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.2f KB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        } else {
            return String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
        }
    }

    /**
     * Duplica un archivo ZIP agregando timestamp al nombre
     *
     * @param rutaZipOriginal     Ruta completa del ZIP original
     * @param carpetaTipoEleccion Nombre de la carpeta del tipo de elección
     * @param region              Nombre de la región
     * @param directorioBase      Directorio base donde se guardará la copia
     */
    private void duplicarZipConTimestamp(String rutaZipOriginal, String carpetaTipoEleccion,
            String region, Path directorioBase) {
        try {
            String timestamp = DateUtil.getFechaActual("ddMMyyyy_HHmmss");
            String nombreZipConTimestamp = carpetaTipoEleccion + "_" + region + "_" + timestamp + ".zip";
            Path rutaCarpetaHistoricosZip = directorioBase.resolve(carpetaTipoEleccion).resolve(region).resolve("HistoricosZip");

            // Crear carpeta de históricos si no existe
            Files.createDirectories(rutaCarpetaHistoricosZip);

            Path rutaZipDuplicado = rutaCarpetaHistoricosZip.resolve(nombreZipConTimestamp);

            Files.copy(Paths.get(rutaZipOriginal), rutaZipDuplicado, StandardCopyOption.REPLACE_EXISTING);

            if (Boolean.TRUE.equals(Boolean.valueOf(despliegueNube))) {
                String key = carpetaTipoEleccion + KEY_SEPARATOR + region + HISTORICOS_PATH + nombreZipConTimestamp;
                s3Service.subirArchivoBucketReporte(key, rutaZipDuplicado.toFile());
            }

        } catch (IOException e) {
            log.error("Error al duplicar ZIP con timestamp para región {}: {}", region, e.getMessage());
        }
    }

    @Override
    public ResponseEntity<TramaScePuestaCeroDto> eliminarCarpetaDescargaActas() {

        String rutaCarpeta = COP_NFS_PATH.concat(COP_PATH_FILES);
        Path carpeta = Paths.get(rutaCarpeta);

        try {
            if (Files.exists(carpeta)) {
                renombrarYLanzarEliminacionAsync(carpeta, rutaCarpeta);
            } else {
                log.error("La carpeta no existe: {}", rutaCarpeta);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                        TramaScePuestaCeroDto.builder()
                                .mensaje("La carpeta no existe: " + rutaCarpeta)
                                .limpiarCarpetaDescargaActas(false)
                                .build());
            }

            limpiarColeccionesSecundarias();

        } catch (IOException e) {
            log.error("Error al limpiar carpeta: {}", rutaCarpeta, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    TramaScePuestaCeroDto.builder()
                                .mensaje("Error al limpiar la carpeta " + rutaCarpeta)
                                .limpiarCarpetaDescargaActas(false)
                                .build());
        }

        return ResponseEntity.ok(
                TramaScePuestaCeroDto.builder()
                        .mensaje("Contenido de carpeta eliminado correctamente")
                        .limpiarCarpetaDescargaActas(true)
                        .build());
    }

    private void renombrarYLanzarEliminacionAsync(Path carpeta, String rutaCarpeta) throws IOException {
        log.info("eliminarCarpetaDescargaActas - limpiando contenido de carpeta: {}", rutaCarpeta);

        // Renombrar la carpeta actual a un nombre temporal para liberar el path de inmediato
        Path carpetaTemp = Paths.get(rutaCarpeta + "_deleting_" + System.currentTimeMillis());
        try {
            Files.move(carpeta, carpetaTemp, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            // Algunos NFS no soportan ATOMIC_MOVE, reintentar sin esa opcion
            log.warn("eliminarCarpetaDescargaActas - ATOMIC_MOVE no soportado, reintentando: {}", e.getMessage());
            Files.move(carpeta, carpetaTemp);
        }

        // Recrear la carpeta original vacia para que el sistema pueda usarla de inmediato
        Files.createDirectories(carpeta);
        log.info("eliminarCarpetaDescargaActas - carpeta nueva vacia creada: {}", rutaCarpeta);

        // Lanzar eliminacion en background con pool paralelo de 10 hilos
        CompletableFuture.runAsync(() -> eliminarCarpetaTemporalEnBackground(carpetaTemp));

        log.info("eliminarCarpetaDescargaActas - carpeta renombrada y eliminacion en background iniciada");
    }

    private void eliminarCarpetaTemporalEnBackground(Path carpetaTemp) {
        log.info("eliminarCarpetaDescargaActas [background] - iniciando eliminacion paralela de: {}", carpetaTemp);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        try {
            List<Path> paths;
            try (Stream<Path> walk = Files.walk(carpetaTemp)) {
                paths = walk
                        .filter(path -> !path.equals(carpetaTemp))
                        .sorted((a, b) -> b.getNameCount() - a.getNameCount())
                        .toList();
            }
            log.info("eliminarCarpetaDescargaActas [background] - {} paths a eliminar", paths.size());

            for (Path path : paths) {
                pool.submit(() -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        log.error("eliminarCarpetaDescargaActas [background] - error al eliminar {}: {}", path.getFileName(), e.getMessage());
                    }
                });
            }

            pool.shutdown();
            if (!pool.awaitTermination(2, TimeUnit.HOURS)) {
                log.warn("eliminarCarpetaDescargaActas [background] - timeout alcanzado, forzando shutdown");
                pool.shutdownNow();
            }

            Files.deleteIfExists(carpetaTemp);
            log.info("eliminarCarpetaDescargaActas [background] - eliminacion completada: {}", carpetaTemp);

        } catch (IOException e) {
            log.error("eliminarCarpetaDescargaActas [background] - error al listar archivos: {}", e.getMessage());
        } catch (InterruptedException e) {
            log.error("eliminarCarpetaDescargaActas [background] - hilo interrumpido: {}", e.getMessage());
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        } finally {
            if (!pool.isShutdown()) {
                pool.shutdownNow();
            }
        }
    }

    private void limpiarColeccionesSecundarias() {
        // Eliminar registros en las tablas relacionadas
        log.info("Eliminando colecciones de la base de datos secundaria...");
        secondaryMongoTemplate
                .dropCollection(pe.gob.onpe.consultaopbackend.model.bd.documents.secondary.TabArchivo.class);
        secondaryMongoTemplate.dropCollection(TabReporteAutomatico.class);
        secondaryMongoTemplate.dropCollection(TabReporte.class);
        secondaryMongoTemplate.dropCollection(TabCronReporteActas.class);
        log.info("Colecciones de la base de datos secundaria eliminadas exitosamente.");

        log.info("Registros relacionados eliminados exitosamente");
    }

    @Override
    public ResponseEntity<ReporteCronResponse> generarReporteManual(String idConfiguracion) {
        GenericResponse<String> response = new GenericResponse<>();
        Optional<TabCronReporteActas> configOpt = tabProgramacionReporteRepository.findById(idConfiguracion);
        if (configOpt.isPresent()) {

            TabCronReporteActas taskConfig = configOpt.get();
            Double porcentajeContabilizadasActual = validarPorcentajeService
                    .obtenerPorcentageContabilizado(taskConfig.getEleccionId());
            if (porcentajeContabilizadasActual == 100) {
                procesarActas(idConfiguracion);
                response.setMessage("Se esta procesando su reporte manual.");
                response.setSuccess(true);
            } else {
                response.setMessage("El archivo solo puede generarse cuando las actas contabilizadas estén al 100%");
                response.setSuccess(false);
            }

        }

        return new ResponseEntity<>(ReporteCronResponse.builder().response(response).build(), HttpStatus.OK);

    }

}