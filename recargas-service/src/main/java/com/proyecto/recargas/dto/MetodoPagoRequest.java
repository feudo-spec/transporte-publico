package com.proyecto.recargas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class MetodoPagoRequest {

    @NotBlank
    @Size(max = 20)
    private String tipo;

    @Size(max = 50)
    private String alias;

    @Size(max = 100)
    private String referencia;
}
