package com.proyecto.tarjetas.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class UsoRequest {

    /** Lo genera el validador. Si reintenta con el mismo id no se cobra dos veces. */
    @NotNull
    private UUID idOperacion;

    /** Tarifa bruta; el descuento de la tarjeta se aplica en el servicio. */
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal monto;

    @Pattern(regexp = "METRO|METROBUS", message = "debe ser METRO o METROBUS")
    private String sistema;

    @Size(max = 100)
    private String estacionRuta;
}
