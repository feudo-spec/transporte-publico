package com.proyecto.tarjetas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@AllArgsConstructor
public class SaldoResponse {
    private UUID id;
    private String numeroTarjeta;
    private BigDecimal saldo;
}
