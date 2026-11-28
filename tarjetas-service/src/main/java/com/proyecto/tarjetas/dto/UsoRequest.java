package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UsoRequest {

    /** Tarifa bruta; el descuento de la tarjeta se aplica en el servicio. */
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal monto;
}
