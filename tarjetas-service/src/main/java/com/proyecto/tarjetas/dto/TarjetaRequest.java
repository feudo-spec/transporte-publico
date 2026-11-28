package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class TarjetaRequest {

    @NotBlank
    @Size(max = 50)
    private String numeroTarjeta;

    private UUID usuarioId;

    @DecimalMin("0.00")
    private BigDecimal saldoInicial;

    @DecimalMin("0.00")
    @DecimalMax("100.00")
    private BigDecimal porcentajeDescuento;
}
