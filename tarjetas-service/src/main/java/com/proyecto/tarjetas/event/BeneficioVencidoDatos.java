package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;


@JsonIgnoreProperties(ignoreUnknown = true)
public record BeneficioVencidoDatos(Long idTarjeta) {
}
