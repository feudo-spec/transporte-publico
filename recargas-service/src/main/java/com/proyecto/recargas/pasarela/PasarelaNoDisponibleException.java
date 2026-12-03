package com.proyecto.recargas.pasarela;

// PayPal no respondio, respondio con error 5xx o las credenciales no sirven
public class PasarelaNoDisponibleException extends RuntimeException {

    public PasarelaNoDisponibleException(String mensaje) {
        super(mensaje);
    }

    public PasarelaNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
