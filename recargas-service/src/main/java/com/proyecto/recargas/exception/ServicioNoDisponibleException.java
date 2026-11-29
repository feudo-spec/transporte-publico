package com.proyecto.recargas.exception;

/** Falló una consulta previa a la acreditación: no se movió saldo. */
public class ServicioNoDisponibleException extends RuntimeException {
    public ServicioNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
