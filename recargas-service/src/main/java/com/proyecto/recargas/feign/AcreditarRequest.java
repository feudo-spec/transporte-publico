package com.proyecto.recargas.feign;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@AllArgsConstructor
public class AcreditarRequest {
    private UUID tarjetaId;
    private BigDecimal monto;
    private String referencia;
}
