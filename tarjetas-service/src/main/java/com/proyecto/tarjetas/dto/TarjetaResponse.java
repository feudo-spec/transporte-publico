package com.proyecto.tarjetas.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class TarjetaResponse {
    private UUID id;
    private Long idTarjeta;
    private String numeroTarjeta;
    private UUID usuarioId;
    private BigDecimal saldo;
    private String estado;
    private BigDecimal porcentajeDescuento;
    private Integer version;
}
