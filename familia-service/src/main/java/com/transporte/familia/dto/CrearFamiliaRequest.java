package com.transporte.familia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para crear una familia. El titular es el usuario del token")
public record CrearFamiliaRequest(
        @Schema(example = "Familia Pérez")
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 60, message = "El nombre admite hasta 60 caracteres")
        String nombre) {
}
