package com.transporte.familia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Límite de recarga de un usuario, para recargas-service")
public record LimiteFamiliarResponse(
        boolean esDependiente,
        @Schema(description = "null si no es dependiente") Long familiaId,
        @Schema(description = "null si no es dependiente o no tiene límite") BigDecimal limiteMensualRecarga) {
}
