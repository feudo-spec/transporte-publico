package com.transporte.beneficios.controller;

import com.transporte.beneficios.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.UUID;

final class TokenUtil {

    private TokenUtil() {
    }

    static UUID idUsuario(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "El token no corresponde a un usuario");
        }
    }

    static boolean esAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("ADMINISTRADOR");
    }
}
