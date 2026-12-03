package com.proyecto.recargas.pasarela;

public record ResultadoCobro(Estado estado, String referencia, String motivo, Pagador pagador) {

    public enum Estado { APROBADO, RECHAZADO, SIN_APROBAR }

    // la cuenta PayPal con la que se pago
    public record Pagador(String id, String correo) {
    }

    public static ResultadoCobro aprobado(String referencia, Pagador pagador) {
        return new ResultadoCobro(Estado.APROBADO, referencia, null, pagador);
    }

    public static ResultadoCobro rechazado(String motivo) {
        return new ResultadoCobro(Estado.RECHAZADO, null, motivo, null);
    }

    public static ResultadoCobro sinAprobar() {
        return new ResultadoCobro(Estado.SIN_APROBAR, null, null, null);
    }
}
