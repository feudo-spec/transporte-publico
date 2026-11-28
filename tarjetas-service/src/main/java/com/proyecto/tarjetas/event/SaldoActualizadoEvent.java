package com.proyecto.tarjetas.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Evento publicado cuando cambia el saldo. tipo: ACREDITACION | DEBITO. */
public record SaldoActualizadoEvent(
        UUID tarjetaId,
        String numeroTarjeta,
        UUID usuarioId,
        BigDecimal saldoAnterior,
        BigDecimal saldoNuevo,
        BigDecimal monto,
        String tipo,
        LocalDateTime fecha) {
}
