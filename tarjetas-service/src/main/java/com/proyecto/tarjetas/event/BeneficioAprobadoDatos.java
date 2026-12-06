package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;


@JsonIgnoreProperties(ignoreUnknown = true)
public record BeneficioAprobadoDatos(Long idTarjeta, BigDecimal porcentajeDescuento) {
}
