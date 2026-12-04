package com.transporte.familia.client;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/** Los alias admiten también los nombres que usa hoy usuarios-service en sus otras respuestas. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UsuarioResponse(
        @JsonAlias("idUsuario") UUID id,
        String cedula,
        @JsonAlias("nombres") String nombre,
        @JsonAlias("apellidos") String apellido,
        String correo,
        String estado) {
}
