package com.proyecto.tarjetas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class UsoResponse {
    private String numeroTarjeta;
    private BigDecimal montoOriginal;
    private BigDecimal descuentoAplicado;
    private BigDecimal montoDebitado;
    private BigDecimal saldoRestante;
}
