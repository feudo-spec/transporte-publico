package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class TarjetaRequest {

    @NotBlank
    @Pattern(regexp = "\\d{8}", message = "debe tener 8 dígitos")
    private String numeroTarjeta;
}
