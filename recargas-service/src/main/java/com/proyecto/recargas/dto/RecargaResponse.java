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
    private Long tarjetaId;
    private UUID usuarioId;
    private Long metodoPagoId;
    private BigDecimal monto;
    private String estado;
    private String referenciaPasarela;
    // link de PayPal donde el usuario aprueba el pago; solo viene al crear la recarga
    private String urlAprobacion;
    private String motivoRechazo;
    private LocalDateTime fechaSolicitud;
    private LocalDateTime fechaConfirmacion;
}
