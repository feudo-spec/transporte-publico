package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

/** Consumido desde beneficios-service: asigna el descuento a las tarjetas del usuario. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BeneficioAprobadoEvent(
        UUID usuarioId,
        BigDecimal porcentajeDescuento) {
}
