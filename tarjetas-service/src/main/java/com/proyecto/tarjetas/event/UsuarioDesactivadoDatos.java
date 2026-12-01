package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.UUID;

/** Publica usuarios-service. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UsuarioDesactivadoDatos(UUID idUsuario, Instant desactivadoEn) {
}
