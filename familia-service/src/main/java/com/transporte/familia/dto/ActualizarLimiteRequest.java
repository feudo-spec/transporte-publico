package com.transporte.familia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Sin anotaciones de validación a propósito: un límite inválido responde 422 desde el servicio. */
@Schema(description = "Nuevo límite mensual de recarga de un dependiente")
public record ActualizarLimiteRequest(
        @Schema(example = "50.00", minimum = "1.00", maximum = "500.00")
        BigDecimal limiteMensualRecarga) {
}
