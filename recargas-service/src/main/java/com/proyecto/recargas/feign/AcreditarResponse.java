package com.proyecto.recargas.feign;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AcreditarResponse {
    private UUID tarjetaId;
    private BigDecimal saldoAnterior;
    private BigDecimal montoRecargado;
    private BigDecimal saldoNuevo;
}
