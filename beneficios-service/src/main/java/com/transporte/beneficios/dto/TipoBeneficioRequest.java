package com.transporte.beneficios.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TipoBeneficioRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 60, message = "El nombre no puede superar 60 caracteres")
        String nombre,

        @NotNull(message = "El porcentaje de descuento es obligatorio")
        @DecimalMin(value = "0.01", message = "El porcentaje debe ser mayor que 0")
        @DecimalMax(value = "100.00", message = "El porcentaje no puede superar 100")
        @Digits(integer = 3, fraction = 2, message = "El porcentaje admite hasta 2 decimales")
        BigDecimal porcentajeDescuento,

        @Size(max = 2000, message = "Los requisitos no pueden superar 2000 caracteres")
        String requisitos,

        @NotNull(message = "La vigencia en meses es obligatoria")
        @Min(value = 1, message = "La vigencia debe ser de al menos 1 mes")
        @Max(value = 120, message = "La vigencia no puede superar 120 meses")
        Integer vigenciaMeses,

        Boolean activo
) {
}
