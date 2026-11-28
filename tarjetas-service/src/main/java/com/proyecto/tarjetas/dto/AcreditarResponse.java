package com.proyecto.tarjetas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@AllArgsConstructor
public class AcreditarResponse {
    private UUID tarjetaId;
    private BigDecimal saldoAnterior;
    private BigDecimal montoRecargado;
    private BigDecimal saldoNuevo;
}
