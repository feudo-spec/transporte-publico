package com.proyecto.tarjetas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class SaldoResponse {
    private Long idTarjeta;
    private String numeroTarjeta;
    private BigDecimal saldo;
}
