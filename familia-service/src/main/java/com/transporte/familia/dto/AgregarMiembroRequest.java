package com.transporte.familia.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Miembro que se agrega a la familia (nunca como titular)")
public record AgregarMiembroRequest(
        @Schema(example = "8-123-456")
        @NotBlank(message = "La cédula es obligatoria")
        @Size(max = 20, message = "La cédula admite hasta 20 caracteres")
        String cedula,

        @Schema(example = "HIJO", allowableValues = {"HIJO", "CONYUGE", "PADRE_MADRE", "HERMANO", "OTRO"})
        @NotBlank(message = "El parentesco es obligatorio")
        @Pattern(regexp = "HIJO|CONYUGE|PADRE_MADRE|HERMANO|OTRO",
                message = "El parentesco debe ser HIJO, CONYUGE, PADRE_MADRE, HERMANO u OTRO")
        String parentesco,

        @Schema(example = "30.00")
        @NotNull(message = "El limiteMensualRecarga es obligatorio")
        @DecimalMin(value = "1.00", message = "El límite mensual mínimo es 1.00")
        @DecimalMax(value = "500.00", message = "El límite mensual máximo es 500.00")
        @Digits(integer = 3, fraction = 2, message = "El límite mensual admite hasta 2 decimales")
        BigDecimal limiteMensualRecarga) {
}
