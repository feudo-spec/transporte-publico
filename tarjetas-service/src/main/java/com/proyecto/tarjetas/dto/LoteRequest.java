package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record LoteRequest(@NotNull @Min(1) @Max(500) Integer cantidad) {
}
