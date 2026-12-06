package com.proyecto.tarjetas.exception;

public class SaldoMaximoException extends RuntimeException {
    public SaldoMaximoException(String mensaje) {
        super(mensaje);
    }
}
