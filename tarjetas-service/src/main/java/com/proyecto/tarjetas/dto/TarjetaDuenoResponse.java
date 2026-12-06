package com.proyecto.tarjetas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Lo que consulta recargas-service antes de acreditar. */
public record TarjetaDuenoResponse(Long idTarjeta, UUID idUsuario, String estado, BigDecimal saldo,
                                   LocalDate fechaVencimiento) {
}
