package com.proyecto.tarjetas.dto;

import java.util.UUID;

/** Lo que consulta beneficios-service antes de registrar una solicitud. */
public record TarjetaValidacionResponse(Long idTarjeta, UUID idUsuario, String estado) {
}
