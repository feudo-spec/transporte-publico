package com.proyecto.recargas.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class RecargaResponse {
    private UUID id;
    private UUID tarjetaId;
    private UUID usuarioId;
    private UUID metodoPagoId;
    private BigDecimal monto;
    private String estado;
    private String referenciaPago;
    private LocalDateTime fechaRecarga;
}
