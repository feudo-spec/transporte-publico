package com.transporte.transacciones.dto;

import com.transporte.transacciones.entity.PagoPasaje;

import java.math.BigDecimal;

public record PasajeResponse(Long idPago, String sistema, String estacionRuta, BigDecimal tarifaBase,
                             BigDecimal descuentoAplicado, BigDecimal montoCobrado) {

    public static PasajeResponse de(PagoPasaje pago) {
        return new PasajeResponse(pago.getIdPago(), pago.getSistema(), pago.getEstacionRuta(), pago.getTarifaBase(),
                pago.getDescuentoAplicado(), pago.getMontoCobrado());
    }
}
