package com.proyecto.tarjetas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class AcreditarResponse {
    private Long idTarjeta;
    private BigDecimal saldoAnterior;
    private BigDecimal montoRecargado;
    private BigDecimal saldoNuevo;
}
