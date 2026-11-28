package com.proyecto.recargas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.UUID;

@Data
public class MetodoPagoRequest {

    @NotNull
    private UUID usuarioId;

    @NotBlank
    @Size(max = 20)
    private String tipo;

    @Size(max = 50)
    private String alias;

    @Size(max = 100)
    private String referencia;
}
