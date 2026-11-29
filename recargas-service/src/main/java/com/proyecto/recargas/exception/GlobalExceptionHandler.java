package com.proyecto.recargas.exception;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(RecursoNoEncontradoException e) {
        return build(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(OperacionInvalidaException.class)
    public ResponseEntity<Map<String, Object>> invalida(OperacionInvalidaException e) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(LimiteMensualException.class)
    public ResponseEntity<Map<String, Object>> limiteMensual(LimiteMensualException e) {
        ResponseEntity<Map<String, Object>> respuesta = build(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        respuesta.getBody().put("codigo", "LIMITE_MENSUAL");
        return respuesta;
    }

    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ResponseEntity<Map<String, Object>> noDisponible(ServicioNoDisponibleException e) {
        log.error(e.getMessage(), e);
        return build(HttpStatus.BAD_GATEWAY, e.getMessage());
    }

    /** Errores de tarjetas-service: 404/409/422 se propagan; el resto es un fallo del servicio remoto. */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<Map<String, Object>> tarjetas(FeignException e) {
        log.error("Error al llamar a tarjetas-service (status {})", e.status(), e);
        return switch (e.status()) {
            case 404 -> build(HttpStatus.NOT_FOUND, "Tarjeta no encontrada");
            case 409 -> build(HttpStatus.CONFLICT, "La tarjeta fue modificada concurrentemente, reintente");
            case 422 -> build(HttpStatus.UNPROCESSABLE_ENTITY, "tarjetas-service rechazó la acreditación");
            default -> build(HttpStatus.BAD_GATEWAY, "No se pudo confirmar la acreditación en tarjetas-service");
        };
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validacion(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, msg);
    }

    private ResponseEntity<Map<String, Object>> build(HttpStatus status, String mensaje) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", status.value());
        body.put("error", mensaje);
        return ResponseEntity.status(status).body(body);
    }
}
