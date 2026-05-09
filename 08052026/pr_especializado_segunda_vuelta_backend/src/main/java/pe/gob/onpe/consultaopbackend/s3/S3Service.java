package pe.gob.onpe.consultaopbackend.s3;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pe.gob.onpe.consultaopbackend.config.S3Properties;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Iterable;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.transfer.s3.S3TransferManager;
import software.amazon.awssdk.transfer.s3.model.DownloadFileRequest;
import software.amazon.awssdk.transfer.s3.model.FileDownload;
import software.amazon.awssdk.transfer.s3.model.UploadFileRequest;
import software.amazon.awssdk.transfer.s3.model.UploadRequest;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class S3Service {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final S3Properties properties;

    private final S3TransferManager transferManager;

    @Value("${pr.nfs.actas.destino}")
    private String RUTA_BASE_DESTINO;

    public void copiarReporteDesdeEfsAS3(String nombreArchivo, String ruta) {
        Path pathEfs = Paths.get(ruta)
                .resolve(nombreArchivo);

        if (Files.notExists(pathEfs)) {
            log.error("El archivo no existe en EFS {}", pathEfs);
            return;
        }

        try {
            String key = ruta.endsWith("/")
                    ? ruta + nombreArchivo
                    : ruta + "/" + nombreArchivo;

            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(properties.getBucketName())
                            .key(key)
                            .build(),
                    pathEfs);

            log.info("Archivo {} copiado de EFS a S3 en {}",
                    nombreArchivo, key);

        } catch (Exception e) {
            log.error("Error al copiar archivo de EFS a S3", e);
        }
    }

    public List<String> listarObjetosBucketActas() {
        log.info("bucket actas name: {}", properties.getBucketActasName());
        log.info("aws prefix actas: {}", properties.getS3().getKeyActasPrefix());
        List<String> keys = new ArrayList<>();
        ListObjectsV2Request request = ListObjectsV2Request.builder()
                .bucket(properties.getBucketActasName())
                .prefix(properties.getS3().getKeyActasPrefix())
                .build();

        ListObjectsV2Iterable responses = s3Client.listObjectsV2Paginator(request);
        for (ListObjectsV2Response response : responses) {
            response.contents().forEach(s3Object -> keys.add(s3Object.key()));
        }
        log.info("Encontrados {} objetos en s3://{}/{}", keys.size(), properties.getBucketActasName(), properties.getS3().getKeyActasPrefix());
        return keys;
    }

    public void descargarObjetoBucketActas(String key, String rutaDestino) throws IOException {
        Path destino = Paths.get(rutaDestino);

        Files.createDirectories(destino.getParent());

        DownloadFileRequest downloadFileRequest = DownloadFileRequest.builder()
                .getObjectRequest(b -> b.bucket(properties.getBucketActasName()).key(key))
                .destination(destino)
                .build();

        FileDownload download = transferManager.downloadFile(downloadFileRequest);
        download.completionFuture().join();
        log.info("Descargado: s3://{}/{} -> {}", properties.getBucketActasName(), key, rutaDestino);
    }

    public void subirArchivoBucketReporte(String key, File archivo) {
        if (!archivo.exists()) {
            throw new IllegalArgumentException("El archivo no existe: " + archivo.getAbsolutePath());
        }

        String fullKey = properties.getS3().getKeyReportesPrefix() + RUTA_BASE_DESTINO + "/" + key;

        UploadFileRequest uploadFileRequest = UploadFileRequest.builder()
                .putObjectRequest(b -> b.bucket(properties.getBucketName()).key(fullKey))
                .source(archivo.toPath())
                .build();

        var upload = transferManager.uploadFile(uploadFileRequest);
        upload.completionFuture().join();
        log.info("Subido: {} -> s3://{}/{}", archivo.getAbsolutePath(), properties.getBucketName(), fullKey);
    }

    public List<String> listarObjetosBucketReporte() {
        String basePrefix = properties.getS3().getKeyReportesPrefix() + RUTA_BASE_DESTINO;
        // Si no termina con '/', se lo añadimos para construir correctamente
        if (!basePrefix.endsWith("/")) {
            basePrefix = basePrefix + "/";
        }

        String fullPrefix = basePrefix;

        List<String> keys = new ArrayList<>();
        try {
            ListObjectsV2Request request = ListObjectsV2Request.builder()
                    .bucket(properties.getBucketName())
                    .prefix(fullPrefix)
                    .build();

            ListObjectsV2Iterable responses = s3Client.listObjectsV2Paginator(request);
            for (ListObjectsV2Response response : responses) {
                response.contents().forEach(s3Object -> keys.add(s3Object.key()));
            }
            log.info("Encontrados {} objetos en s3://{}/{}", keys.size(), properties.getBucketName(), fullPrefix);
        } catch (Exception e) {
            log.error("Error al listar objetos en bucket de reportes con prefijo {}: {}", fullPrefix, e.getMessage(), e);
        }
        return keys;
    }

    public long obtenerTamanioObjeto(String key) {
        try {
            var head = s3Client.headObject(b -> b.bucket(properties.getBucketName()).key(key));
            return head.contentLength();
        } catch (Exception e) {
            log.error("Error al obtener tamaño del objeto {}: {}", key, e.getMessage());
            return 0L;
        }
    }

    public Date obtenerFechaModificacion(String key) {
        try {
            var head = s3Client.headObject(b -> b.bucket(properties.getBucketName()).key(key));
            return Date.from(head.lastModified());
        } catch (Exception e) {
            log.error("Error al obtener fecha de modificación del objeto {}: {}", key, e.getMessage());
            return null;
        }
    }

    public boolean fileExistsKey(String key) {
        try {
            s3Client.headObject(builder -> builder
                    .bucket(properties.getBucketName())
                    .key(key));
            return true;
        } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException e) {
            log.error("No se encontro key: {} en buket: {}", key, properties.getBucketName());
            return false;
        } catch (Exception e) {
            log.error("Error verificando existencia de {}", key, e);
            return false;
        }
    }

    public String generateUrlPresignerKey(String key) {
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(properties.getBucketName())
                .key(key)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(1))
                .getObjectRequest(getObjectRequest)
                .build();

        PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(presignRequest);
        return presignedRequest.url().toString();
    }

    public boolean fileExistsActaKey(String key) {
        try {
            s3Client.headObject(builder -> builder
                    .bucket(properties.getBucketActasName())
                    .key(key));
            return true;
        } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException e) {
            log.error("No se encontro key: {} en buket: {}", key, properties.getBucketActasName());
            return false;
        } catch (Exception e) {
            log.error("Error verificando existencia de {}", key, e);
            return false;
        }
    }

    public String generateUrlPresignerActaKey(String key) {
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(properties.getBucketActasName())
                .key(key)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(1))
                .getObjectRequest(getObjectRequest)
                .build();

        PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(presignRequest);
        return presignedRequest.url().toString();
    }

    public void limpiarBucket() {
        String bucket = properties.getBucketName();
        String continuationToken = null;

        ExecutorService executor = Executors.newFixedThreadPool(10);

        try {

            do {

                ListObjectsV2Request listRequest = ListObjectsV2Request.builder()
                        .bucket(bucket)
                        .maxKeys(1000)
                        .continuationToken(continuationToken)
                        .build();

                ListObjectsV2Response listResponse = s3Client.listObjectsV2(listRequest);

                List<ObjectIdentifier> objectsToDelete = new ArrayList<>();

                for (S3Object s3Object : listResponse.contents()) {
                    objectsToDelete.add(
                            ObjectIdentifier.builder()
                                    .key(s3Object.key())
                                    .build()
                    );
                }

                if (!objectsToDelete.isEmpty()) {

                    executor.submit(() -> {
                        try {

                            DeleteObjectsRequest deleteRequest = DeleteObjectsRequest.builder()
                                    .bucket(bucket)
                                    .delete(Delete.builder().objects(objectsToDelete).build())
                                    .build();

                            s3Client.deleteObjects(deleteRequest);

                            log.info("Eliminados {} archivos", objectsToDelete.size());

                        } catch (Exception e) {
                            log.error("Error eliminando batch de archivos", e);
                        }
                    });
                }

                continuationToken = listResponse.nextContinuationToken();

            } while (continuationToken != null);

        } catch (Exception e) {
            log.error("Error listando objetos del bucket", e);

        } finally {

            executor.shutdown();

            try {
                if (!executor.awaitTermination(30, TimeUnit.MINUTES)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }

        }
        log.info("Limpieza completa del bucket {}", bucket);
    }

    /**
     * Descarga un objeto del bucket de actas como InputStream, sin escribir a disco.
     * Usar en modo nube para streaming directo hacia el ZipOutputStream.
     * El caller es responsable de cerrar el InputStream.
     */
    public InputStream getInputStreamObjetoBucketActas(String key) {
        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(properties.getBucketActasName())
                .key(key)
                .build();
        return s3Client.getObject(request, ResponseTransformer.toInputStream());
    }

    /**
     * Sube un ZIP desde un InputStream directamente al bucket de reportes,
     * sin necesidad de escribir el archivo a disco.
     * Usa S3TransferManager con AsyncRequestBody para multipart upload automático.
     *
     * @param key         Clave destino en S3 (sin el prefijo de reportes)
     * @param inputStream Stream del contenido ZIP. Se cierra internamente al finalizar.
     */
    public void subirZipStreamAS3(String key, InputStream inputStream) {
        String fullKey = properties.getS3().getKeyReportesPrefix() + "/" + key;
        String bucket  = properties.getBucketName();
        log.info("Iniciando multipart upload a s3://{}/{}", bucket, fullKey);

        String uploadId = null;
        List<CompletedPart> partsCompletadas = new ArrayList<>();
        int partNumber = 1;

        try {
            // 1. Iniciar multipart upload
            CreateMultipartUploadResponse initResponse = s3Client.createMultipartUpload(
                    CreateMultipartUploadRequest.builder()
                            .bucket(bucket)
                            .key(fullKey)
                            .build());
            uploadId = initResponse.uploadId();
            log.debug("Multipart upload iniciado, uploadId={}", uploadId);

            // 2. Leer el stream en chunks de 8 MB y subir cada parte
            // S3 exige mínimo 5 MB por parte (excepto la última); usamos 8 MB de margen.
            byte[] buffer = new byte[8 * 1024 * 1024];
            int bytesLeidos;
            while ((bytesLeidos = inputStream.readNBytes(buffer, 0, buffer.length)) > 0) {
                UploadPartResponse partResponse = s3Client.uploadPart(
                        UploadPartRequest.builder()
                                .bucket(bucket)
                                .key(fullKey)
                                .uploadId(uploadId)
                                .partNumber(partNumber)
                                .contentLength((long) bytesLeidos)
                                .build(),
                        RequestBody.fromBytes(Arrays.copyOf(buffer, bytesLeidos)));

                partsCompletadas.add(CompletedPart.builder()
                        .partNumber(partNumber)
                        .eTag(partResponse.eTag())
                        .build());
                log.debug("Parte {} subida ({} bytes)", partNumber, bytesLeidos);
                partNumber++;
            }

            // 3. Completar el multipart upload
            s3Client.completeMultipartUpload(
                    CompleteMultipartUploadRequest.builder()
                            .bucket(bucket)
                            .key(fullKey)
                            .uploadId(uploadId)
                            .multipartUpload(CompletedMultipartUpload.builder()
                                    .parts(partsCompletadas)
                                    .build())
                            .build());

            log.info("Multipart upload completado: s3://{}/{} ({} partes)", bucket, fullKey, partsCompletadas.size());

        } catch (Exception e) {
            log.error("Error en multipart upload a s3://{}/{}: {}", bucket, fullKey, e.getMessage(), e);
            // Abortar para no dejar partes huérfanas en S3
            if (uploadId != null) {
                try {
                    s3Client.abortMultipartUpload(AbortMultipartUploadRequest.builder()
                            .bucket(bucket)
                            .key(fullKey)
                            .uploadId(uploadId)
                            .build());
                    log.warn("Multipart upload abortado: uploadId={}", uploadId);
                } catch (Exception ex) {
                    log.error("Error abortando multipart upload {}: {}", uploadId, ex.getMessage());
                }
            }
        }
    }

}
