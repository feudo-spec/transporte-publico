package com.transporte.transacciones.dto;

import com.transporte.transacciones.entity.PagoPasaje;

import java.math.BigDecimal;
import java.time.Instant;

public record PagoResponse(Long idPago, Long idTransaccion, Long idTarjeta, String sistema, String estacionRuta,
                           BigDecimal tarifaBase, BigDecimal descuentoAplicado, BigDecimal montoCobrado,
                           BigDecimal saldoResultante, Instant fechaHora) {

    public static PagoResponse de(PagoPasaje pago) {
        var t = pago.getTransaccion();
        return new PagoResponse(pago.getIdPago(), t.getIdTransaccion(), t.getIdTarjeta(), pago.getSistema(),
                pago.getEstacionRuta(), pago.getTarifaBase(), pago.getDescuentoAplicado(), pago.getMontoCobrado(),
                t.getSaldoResultante(), t.getFechaHora());
    }
}
