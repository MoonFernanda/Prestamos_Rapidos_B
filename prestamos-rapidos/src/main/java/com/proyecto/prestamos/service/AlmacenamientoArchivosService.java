package com.proyecto.prestamos.service;

import com.proyecto.prestamos.exception.ApiException;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Guarda y lee los documentos adjuntos en disco.
 * Seguridad: el tipo se detecta por la "firma" del contenido (no por la extensión que manda
 * el navegador), el nombre en disco es un UUID y nunca se usa el nombre enviado por el usuario
 * para construir rutas.
 */
@Slf4j
@Service
public class AlmacenamientoArchivosService {

    /** Archivo ya validado y listo para guardarse. */
    public record ArchivoValidado(byte[] contenido, String nombreOriginal, String tipoContenido,
                                  String extension, String sha256) {
    }

    private final Path directorioBase;
    private final long tamanioMaximoBytes;

    public AlmacenamientoArchivosService(@Value("${app.documentos.directorio}") String directorio,
                                         @Value("${app.documentos.tamanio-maximo-mb}") long tamanioMaximoMb) {
        this.directorioBase = Path.of(directorio).toAbsolutePath().normalize();
        this.tamanioMaximoBytes = tamanioMaximoMb * 1024 * 1024;
        log.info("Documentos adjuntos en: {}", this.directorioBase);
    }

    /** Valida un archivo subido (nombreCampo se usa en los mensajes de error). */
    public ArchivoValidado validar(MultipartFile archivo, String nombreCampo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new DatosInvalidosException("DOCUMENTO_REQUERIDO", "Adjunte el documento: " + nombreCampo);
        }
        try {
            return validar(archivo.getBytes(), archivo.getOriginalFilename(), nombreCampo);
        } catch (IOException e) {
            throw new DatosInvalidosException("DOCUMENTO_ILEGIBLE", "No se pudo leer el archivo: " + nombreCampo);
        }
    }

    public ArchivoValidado validar(byte[] contenido, String nombreOriginal, String nombreCampo) {
        if (contenido == null || contenido.length == 0) {
            throw new DatosInvalidosException("DOCUMENTO_REQUERIDO", "Adjunte el documento: " + nombreCampo);
        }
        if (contenido.length > tamanioMaximoBytes) {
            throw new DatosInvalidosException("DOCUMENTO_DEMASIADO_GRANDE",
                    nombreCampo + ": el archivo supera el máximo de " + (tamanioMaximoBytes / 1024 / 1024) + " MB");
        }
        String[] tipo = detectarTipo(contenido);
        if (tipo == null) {
            throw new DatosInvalidosException("DOCUMENTO_FORMATO_INVALIDO",
                    nombreCampo + ": solo se aceptan archivos PDF, JPG o PNG");
        }
        return new ArchivoValidado(contenido, limpiarNombre(nombreOriginal, tipo[1]), tipo[0], tipo[1], sha256(contenido));
    }

    /** Guarda el archivo y devuelve el nombre interno (relativo al directorio base). */
    public String guardar(Long solicitudId, ArchivoValidado archivo) {
        String relativo = "solicitud-" + solicitudId + "/" + UUID.randomUUID() + "." + archivo.extension();
        Path destino = resolver(relativo);
        try {
            Files.createDirectories(destino.getParent());
            Path temporal = Files.createTempFile(destino.getParent(), "subida-", ".tmp");
            Files.write(temporal, archivo.contenido());
            Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            log.error("No se pudo guardar el documento en {}", destino, e);
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ALMACENAMIENTO_FALLIDO",
                    "No se pudo guardar el documento; intente nuevamente");
        }
        return relativo;
    }

    public boolean existe(String relativo) {
        return relativo != null && Files.isRegularFile(resolver(relativo));
    }

    /** Vuelve a escribir un archivo en la MISMA ruta interna (solo para restaurar documentos de demostración). */
    public void restaurar(String relativo, byte[] contenido) {
        Path destino = resolver(relativo);
        try {
            Files.createDirectories(destino.getParent());
            Files.write(destino, contenido);
        } catch (IOException e) {
            log.error("No se pudo restaurar el documento en {}", destino, e);
        }
    }

    public byte[] leer(String relativo) {
        Path ruta = resolver(relativo);
        if (!Files.isRegularFile(ruta)) {
            throw new RecursoNoEncontradoException("ARCHIVO_NO_ENCONTRADO",
                    "El archivo del documento no se encuentra en el servidor");
        }
        try {
            return Files.readAllBytes(ruta);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ALMACENAMIENTO_FALLIDO",
                    "No se pudo leer el documento");
        }
    }

    /** Borrado silencioso: se usa al revertir o reemplazar un archivo. */
    public void eliminar(String relativo) {
        if (relativo == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolver(relativo));
        } catch (IOException e) {
            log.warn("No se pudo eliminar el archivo {}", relativo);
        }
    }

    /**
     * Eliminación segura (mejor esfuerzo): sobrescribe el contenido con ceros antes de borrar.
     * En discos SSD o con copias de respaldo no garantiza la destrucción física; en producción
     * se recomienda además cifrado en reposo del volumen de documentos.
     */
    public void eliminarSeguro(String relativo) {
        if (relativo == null) {
            return;
        }
        Path ruta = resolver(relativo);
        try {
            if (Files.isRegularFile(ruta)) {
                long tamanio = Files.size(ruta);
                try (var canal = java.nio.channels.FileChannel.open(ruta, java.nio.file.StandardOpenOption.WRITE)) {
                    java.nio.ByteBuffer ceros = java.nio.ByteBuffer.allocate(8192);
                    long escrito = 0;
                    while (escrito < tamanio) {
                        ceros.clear();
                        ceros.limit((int) Math.min(ceros.capacity(), tamanio - escrito));
                        escrito += canal.write(ceros);
                    }
                    canal.force(true);
                }
            }
            Files.deleteIfExists(ruta);
        } catch (IOException e) {
            log.warn("No se pudo eliminar de forma segura un archivo de documentos");
        }
    }

    /** Evita que una ruta guardada apunte fuera del directorio de documentos. */
    private Path resolver(String relativo) {
        Path ruta = directorioBase.resolve(relativo).normalize();
        if (!ruta.startsWith(directorioBase)) {
            throw new DatosInvalidosException("RUTA_INVALIDA", "Ruta de archivo no válida");
        }
        return ruta;
    }

    /** {tipoContenido, extension} según los primeros bytes; null si no es PDF/JPG/PNG. */
    private static String[] detectarTipo(byte[] b) {
        if (b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') {
            return new String[]{"application/pdf", "pdf"};
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return new String[]{"image/png", "png"};
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return new String[]{"image/jpeg", "jpg"};
        }
        return null;
    }

    private static String limpiarNombre(String nombre, String extension) {
        String base = (nombre == null || nombre.isBlank()) ? "documento." + extension : nombre;
        base = base.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);            // sin rutas
        base = base.replaceAll("[^\\p{L}\\p{N}._ ()-]", "_").trim(); // sin caracteres raros
        if (base.isEmpty()) {
            base = "documento." + extension;
        }
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }

    private static String sha256(byte[] contenido) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
