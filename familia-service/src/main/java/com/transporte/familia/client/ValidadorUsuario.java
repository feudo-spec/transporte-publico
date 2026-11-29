package com.transporte.familia.client;

import com.transporte.familia.exception.ApiException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Traduce las respuestas y los fallos de usuarios-service a errores de familia-service. */
@Component
public class ValidadorUsuario {

    private static final Logger log = LoggerFactory.getLogger(ValidadorUsuario.class);
    private static final String ACTIVO = "ACTIVO";

    private final UsuarioClient client;

    public ValidadorUsuario(UsuarioClient client) {
        this.client = client;
    }

    /** Si no se puede comprobar, no se permite continuar. */
    public void exigirActivo(UUID usuarioId, String autorizacion) {
        UsuarioResponse usuario;
        try {
            usuario = client.obtener(usuarioId, autorizacion);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "USUARIO_NO_ENCONTRADO", "Usuario no encontrado");
        } catch (FeignException e) {
            // caído, tiempo agotado, token rechazado, error interno o respuesta ilegible
            throw noDisponible(usuarioId, e);
        }
        if (usuario == null || usuario.estado() == null) {
            throw noDisponible(usuarioId, null);
        }
        if (!ACTIVO.equals(usuario.estado())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "USUARIO_INACTIVO",
                    "El usuario no está activo");
        }
    }

    private ApiException noDisponible(UUID usuarioId, Exception causa) {
        log.error("No se pudo consultar el usuario {} en usuarios-service", usuarioId, causa);
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE",
                "No se pudo validar el usuario, intente más tarde");
    }
}
