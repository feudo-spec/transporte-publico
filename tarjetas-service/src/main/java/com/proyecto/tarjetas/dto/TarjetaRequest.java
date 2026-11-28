package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** El dueño sale del token; el saldo empieza en 0 y el descuento solo llega por eventos. */
@Data
public class TarjetaRequest {

    @NotBlank
    @Size(max = 50)
    private String numeroTarjeta;
}
