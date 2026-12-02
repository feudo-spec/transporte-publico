package com.transporte.transacciones.messaging;

import java.math.BigDecimal;
import java.util.UUID;

public record SaldoActualizadoDatos(
        UUID idOperacion,
        Long idTarjeta,
        UUID idUsuario,
        String tipo,
        String naturaleza,
        BigDecimal monto,
        BigDecimal saldoAnterior,
        BigDecimal saldoResultante,
        String idReferencia,
        Pasaje pasaje) {

    public record Pasaje(String sistema, String estacionRuta, BigDecimal tarifaBase,
                         BigDecimal descuentoAplicado, BigDecimal montoCobrado) {
    }
}
