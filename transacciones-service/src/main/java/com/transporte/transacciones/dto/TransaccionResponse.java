package com.transporte.transacciones.dto;

import com.transporte.transacciones.entity.Transaccion;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransaccionResponse(Long idTransaccion, UUID idOperacion, Long idTarjeta, String tipo, String naturaleza,
                                  BigDecimal monto, BigDecimal saldoResultante, String idReferencia, Instant fechaHora,
                                  PasajeResponse pasaje) {

    public static TransaccionResponse de(Transaccion t) {
        PasajeResponse pasaje = t.getPagoPasaje() == null ? null : PasajeResponse.de(t.getPagoPasaje());
        return new TransaccionResponse(t.getIdTransaccion(), t.getIdOperacion(), t.getIdTarjeta(), t.getTipo(),
                t.getNaturaleza(), t.getMonto(), t.getSaldoResultante(), t.getIdReferencia(), t.getFechaHora(), pasaje);
    }
}
