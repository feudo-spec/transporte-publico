package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/** Consumido desde beneficios-service: retira el descuento de las tarjetas del usuario. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BeneficioVencidoEvent(UUID usuarioId) {
}
