package com.proyecto.recargas.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class MetodoPagoResponse {
    private UUID id;
    private UUID usuarioId;
    private String tipo;
    private String alias;
    private String referencia;
    private Boolean activo;
    private LocalDateTime fechaCreacion;
}
