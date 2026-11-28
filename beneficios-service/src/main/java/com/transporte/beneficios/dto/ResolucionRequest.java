package com.transporte.beneficios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResolucionRequest(
        @NotBlank(message = "El estado es obligatorio")
        @Pattern(regexp = "APROBADA|RECHAZADA", message = "El estado debe ser APROBADA o RECHAZADA")
        String estado,

        @Size(max = 200, message = "El motivo de rechazo no puede superar 200 caracteres")
        String motivoRechazo
) {
}
