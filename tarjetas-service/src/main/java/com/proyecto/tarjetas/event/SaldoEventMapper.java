package com.proyecto.tarjetas.event;

import com.proyecto.tarjetas.entity.Tarjeta;

import java.math.BigDecimal;
import java.util.UUID;

/** Convierte una operación ya aplicada a la tarjeta en los datos de SaldoActualizado. */
public final class SaldoEventMapper {

    private SaldoEventMapper() {
    }

    public static SaldoActualizadoDatos recarga(Tarjeta tarjeta, BigDecimal saldoAnterior,
                                                BigDecimal monto, String referencia) {
        return new SaldoActualizadoDatos(UUID.randomUUID(), tarjeta.getIdTarjeta(), tarjeta.getUsuarioId(),
                "RECARGA", "CREDITO", monto, saldoAnterior, tarjeta.getSaldo(), referencia, null);
    }

    public static SaldoActualizadoDatos pasaje(Tarjeta tarjeta, BigDecimal saldoAnterior, UUID idOperacion,
                                               SaldoActualizadoDatos.Pasaje pasaje) {
        return new SaldoActualizadoDatos(idOperacion, tarjeta.getIdTarjeta(), tarjeta.getUsuarioId(),
                "PASAJE", "DEBITO", pasaje.montoCobrado(), saldoAnterior, tarjeta.getSaldo(),
                idOperacion.toString(), pasaje);
    }
}
