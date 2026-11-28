package com.transporte.beneficios.service;

import com.transporte.beneficios.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

@Component
public class DocumentoStorage {

    private static final Logger log = LoggerFactory.getLogger(DocumentoStorage.class);

    private static final long TAMANO_MAXIMO = 5L * 1024 * 1024;

    private final Path carpeta;

    public DocumentoStorage(@Value("${documentos.ruta}") String ruta) {
        this.carpeta = Path.of(ruta).toAbsolutePath().normalize();
    }

    public String guardar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw invalido("Falta el documento de soporte o está vacío");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw invalido("El documento supera el tamaño máximo de 5 MB");
        }
        String extension = extensionReal(archivo);
        String nombre = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(carpeta);
            try (InputStream entrada = archivo.getInputStream()) {
                Files.copy(entrada, carpeta.resolve(nombre));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("No se pudo guardar el documento", ex);
        }
        return nombre;
    }

    public Resource cargar(String nombre) {
        Path archivo = resolver(nombre);
        if (!Files.isRegularFile(archivo)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "DOCUMENTO_NO_ENCONTRADO", "El documento no está disponible");
        }
        return new FileSystemResource(archivo);
    }

    public MediaType tipoDeContenido(String nombre) {
        if (nombre.endsWith(".pdf")) {
            return MediaType.APPLICATION_PDF;
        }
        return nombre.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
    }

    public void borrar(String nombre) {
        try {
            Files.deleteIfExists(resolver(nombre));
        } catch (IOException ex) {
            log.warn("No se pudo borrar el documento {}", nombre, ex);
        }
    }

    private Path resolver(String nombre) {
        Path archivo = carpeta.resolve(nombre).normalize();
        if (!archivo.startsWith(carpeta)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "DOCUMENTO_NO_ENCONTRADO", "El documento no está disponible");
        }
        return archivo;
    }

    // se revisan los primeros bytes del archivo, no la extension que manda el cliente
    private String extensionReal(MultipartFile archivo) {
        byte[] inicio;
        try (InputStream entrada = archivo.getInputStream()) {
            inicio = entrada.readNBytes(8);
        } catch (IOException ex) {
            throw invalido("No se pudo leer el documento");
        }
        if (empiezaCon(inicio, 0x25, 0x50, 0x44, 0x46)) {
            return "pdf";
        }
        if (empiezaCon(inicio, 0x89, 0x50, 0x4E, 0x47)) {
            return "png";
        }
        if (empiezaCon(inicio, 0xFF, 0xD8, 0xFF)) {
            return "jpg";
        }
        throw invalido("Solo se aceptan documentos PDF, JPG o PNG");
    }

    private boolean empiezaCon(byte[] datos, int... firma) {
        if (datos.length < firma.length) {
            return false;
        }
        return Arrays.equals(Arrays.copyOf(datos, firma.length), toBytes(firma));
    }

    private byte[] toBytes(int[] valores) {
        byte[] bytes = new byte[valores.length];
        for (int i = 0; i < valores.length; i++) {
            bytes[i] = (byte) valores[i];
        }
        return bytes;
    }

    private ApiException invalido(String mensaje) {
        return new ApiException(HttpStatus.BAD_REQUEST, "DOCUMENTO_INVALIDO", mensaje);
    }
}
