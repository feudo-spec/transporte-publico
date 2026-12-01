package com.proyecto.tarjetas.exception;

public class TarjetaNoEncontradaException extends RuntimeException {
    public TarjetaNoEncontradaException(String mensaje) {
        super(mensaje);
    }
}
