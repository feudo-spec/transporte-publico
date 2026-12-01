package com.proyecto.tarjetas.exception;

public class TarjetaYaVinculadaException extends RuntimeException {
    public TarjetaYaVinculadaException(String mensaje) {
        super(mensaje);
    }
}
