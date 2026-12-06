package com.proyecto.tarjetas.exception;

import com.proyecto.tarjetas.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(TarjetaNoEncontradaException.class)
    public ResponseEntity<ErrorResponse> noEncontrada(TarjetaNoEncontradaException e, HttpServletRequest request) {
        return responder(HttpStatus.NOT_FOUND, "TARJETA_NO_ENCONTRADA", e.getMessage(), request);
    }

    @ExceptionHandler(SaldoInsuficienteException.class)
    public ResponseEntity<ErrorResponse> saldoInsuficiente(SaldoInsuficienteException e, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, "SALDO_INSUFICIENTE", e.getMessage(), request);
    }

    @ExceptionHandler(SaldoMaximoException.class)
    public ResponseEntity<ErrorResponse> saldoMaximo(SaldoMaximoException e, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, "SALDO_MAXIMO_EXCEDIDO", e.getMessage(), request);
    }

    @ExceptionHandler(OperacionInvalidaException.class)
    public ResponseEntity<ErrorResponse> invalida(OperacionInvalidaException e, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, "OPERACION_INVALIDA", e.getMessage(), request);
    }

    @ExceptionHandler(TarjetaYaVinculadaException.class)
    public ResponseEntity<ErrorResponse> yaVinculada(TarjetaYaVinculadaException e, HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, "TARJETA_YA_VINCULADA", e.getMessage(), request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> concurrencia(OptimisticLockingFailureException e, HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, "CONFLICTO_CONCURRENCIA",
                "La tarjeta fue modificada al mismo tiempo por otra operación, reintente", request);
    }

    // dos peticiones con la misma clave de idempotencia al mismo tiempo: gana la primera
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> duplicada(DataIntegrityViolationException e, HttpServletRequest request) {
        log.warn("Restricción de base de datos violada en {}", request.getRequestURI(), e);
        return responder(HttpStatus.CONFLICT, "OPERACION_DUPLICADA",
                "La operación ya se está procesando o ya existe, reintente", request);
    }

    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> noDisponible(ServicioNoDisponibleException e, HttpServletRequest request) {
        return responder(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE", e.getMessage(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccessDeniedException e, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", e.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validacion(MethodArgumentNotValidException e, HttpServletRequest request) {
        String mensaje = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return responder(HttpStatus.BAD_REQUEST, "VALIDACION", mensaje, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> jsonInvalido(HttpMessageNotReadableException e, HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "VALIDACION", "El cuerpo de la petición no es un JSON válido", request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> tipoInvalido(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "VALIDACION", "El valor de " + e.getName() + " no es válido", request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> parametroFaltante(MissingServletRequestParameterException e,
                                                           HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "VALIDACION", "Falta el parámetro " + e.getParameterName(), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> tipoNoSoportado(HttpMediaTypeNotSupportedException e,
                                                         HttpServletRequest request) {
        return responder(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "VALIDACION", "Content-Type no soportado", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> metodoNoPermitido(HttpRequestMethodNotSupportedException e,
                                                           HttpServletRequest request) {
        return responder(HttpStatus.METHOD_NOT_ALLOWED, "METODO_NO_PERMITIDO", "Método HTTP no permitido", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> noExiste(NoResourceFoundException e, HttpServletRequest request) {
        return responder(HttpStatus.NOT_FOUND, "NO_ENCONTRADO", "El recurso no existe", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> inesperado(Exception e, HttpServletRequest request) {
        log.error("Error inesperado en {}", request.getRequestURI(), e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Ocurrió un error inesperado", request);
    }

    private ResponseEntity<ErrorResponse> responder(HttpStatus status, String codigo, String mensaje,
                                                    HttpServletRequest request) {
        return ResponseEntity.status(status).body(ErrorResponse.de(codigo, mensaje, request.getRequestURI()));
    }
}
