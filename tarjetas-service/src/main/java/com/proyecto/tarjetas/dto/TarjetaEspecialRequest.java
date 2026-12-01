package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record TarjetaEspecialRequest(
        @NotNull UUID idUsuario,
        @NotBlank @Pattern(regexp = "ESTUDIANTE|JUBILADO", message = "debe ser ESTUDIANTE o JUBILADO") String tipo) {
}
