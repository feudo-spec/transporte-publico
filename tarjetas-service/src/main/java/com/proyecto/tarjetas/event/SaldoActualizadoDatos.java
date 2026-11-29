package com.proyecto.tarjetas.event;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * datos de SaldoActualizado. tipo: RECARGA | PASAJE. naturaleza: CREDITO | DEBITO.
 * pasaje es null en las recargas.
 */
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

    /** sistema (METRO | METROBUS) y estacionRuta son null si el validador no los envía. */
    public record Pasaje(
            String sistema,
            String estacionRuta,
            BigDecimal tarifaBase,
            BigDecimal descuentoAplicado,
            BigDecimal montoCobrado) {
    }
}
