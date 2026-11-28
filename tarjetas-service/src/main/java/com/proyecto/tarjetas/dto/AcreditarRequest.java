package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class AcreditarRequest {

    @NotNull
    private UUID tarjetaId;

    @NotNull
    @DecimalMin("0.01")
    private BigDecimal monto;
}
