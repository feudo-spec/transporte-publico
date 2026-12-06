package com.proyecto.recargas.feign;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AcreditarResponse {
    private Long idTarjeta;
    private BigDecimal saldoAnterior;
    private BigDecimal montoRecargado;
    private BigDecimal saldoNuevo;
}
