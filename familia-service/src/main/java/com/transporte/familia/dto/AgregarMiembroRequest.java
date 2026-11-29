package com.transporte.familia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Miembro que se agrega a la familia (nunca como titular)")
public record AgregarMiembroRequest(
        @Schema(example = "00000000-0000-4000-8000-000000000002")
        @NotNull(message = "El usuarioId es obligatorio")
        UUID usuarioId,
        @Schema(example = "30.00")
        @NotNull(message = "El limiteMensualRecarga es obligatorio")
        @DecimalMin(value = "1.00", message = "El límite mensual mínimo es 1.00")
        @DecimalMax(value = "500.00", message = "El límite mensual máximo es 500.00")
        @Digits(integer = 3, fraction = 2, message = "El límite mensual admite hasta 2 decimales")
        BigDecimal limiteMensualRecarga) {
}
