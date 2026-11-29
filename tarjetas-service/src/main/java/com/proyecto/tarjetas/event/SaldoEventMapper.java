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
        UUID idOperacion = UUID.randomUUID();
        String idReferencia = referencia == null || referencia.isBlank() ? idOperacion.toString() : referencia;
        return new SaldoActualizadoDatos(idOperacion, tarjeta.getIdTarjeta(), tarjeta.getUsuarioId(),
                "RECARGA", "CREDITO", monto, saldoAnterior, tarjeta.getSaldo(), idReferencia, null);
    }

    
    public static SaldoActualizadoDatos pasaje(Tarjeta tarjeta, BigDecimal saldoAnterior,
                                               SaldoActualizadoDatos.Pasaje pasaje) {
        UUID idOperacion = UUID.randomUUID();
        return new SaldoActualizadoDatos(idOperacion, tarjeta.getIdTarjeta(), tarjeta.getUsuarioId(),
                "PASAJE", "DEBITO", pasaje.montoCobrado(), saldoAnterior, tarjeta.getSaldo(),
                idOperacion.toString(), pasaje);
    }
}
