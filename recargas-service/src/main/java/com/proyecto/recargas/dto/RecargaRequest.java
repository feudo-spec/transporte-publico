package com.proyecto.recargas.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class RecargaRequest {

    @NotNull
    private UUID tarjetaId;

    @NotNull
    private UUID usuarioId;

    @NotNull
    private UUID metodoPagoId;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal monto;
}
