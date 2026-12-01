package com.proyecto.recargas.feign;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class AcreditarRequest {
    private Long idTarjeta;
    private BigDecimal monto;
    private String referencia;
}
