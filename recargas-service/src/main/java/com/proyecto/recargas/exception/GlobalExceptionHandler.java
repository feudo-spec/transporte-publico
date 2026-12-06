package com.proyecto.recargas.exception;

import com.proyecto.recargas.dto.ErrorResponse;
import com.proyecto.recargas.pasarela.PasarelaNoDisponibleException;
import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> noEncontrado(RecursoNoEncontradoException e, HttpServletRequest request) {
        return responder(HttpStatus.NOT_FOUND, "RECURSO_NO_ENCONTRADO", e.getMessage(), request);
    }

    @ExceptionHandler(OperacionInvalidaException.class)
    public ResponseEntity<ErrorResponse> invalida(OperacionInvalidaException e, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, "OPERACION_INVALIDA", e.getMessage(), request);
    }

    @ExceptionHandler(SaldoMaximoException.class)
    public ResponseEntity<ErrorResponse> saldoMaximo(SaldoMaximoException e, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, "SALDO_MAXIMO_EXCEDIDO", e.getMessage(), request);
    }

    @ExceptionHandler(LimiteMensualException.class)
    public ResponseEntity<ErrorResponse> limiteMensual(LimiteMensualException e, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, "LIMITE_MENSUAL", e.getMessage(), request);
    }

    @ExceptionHandler(PagoRechazadoException.class)
    public ResponseEntity<ErrorResponse> pagoRechazado(PagoRechazadoException e, HttpServletRequest request) {
        return responder(HttpStatus.UNPROCESSABLE_ENTITY, "PAGO_RECHAZADO", e.getMessage(), request);
    }

    @ExceptionHandler(PasarelaNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> pasarela(PasarelaNoDisponibleException e, HttpServletRequest request) {
        log.error(e.getMessage(), e);
        return responder(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE", e.getMessage(), request);
    }

    @ExceptionHandler(TarjetaAjenaException.class)
    public ResponseEntity<ErrorResponse> tarjetaAjena(TarjetaAjenaException e, HttpServletRequest request) {
        return responder(HttpStatus.FORBIDDEN, "TARJETA_AJENA", e.getMessage(), request);
    }

    // fallo una consulta previa a la acreditacion: no se movio saldo
    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> noDisponible(ServicioNoDisponibleException e, HttpServletRequest request) {
        log.error(e.getMessage(), e);
        return responder(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE", e.getMessage(), request);
    }

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponse> tarjetas(FeignException e, HttpServletRequest request) {
        log.error("Error al llamar a tarjetas-service (status {})", e.status(), e);
        return switch (e.status()) {
            case 404 -> responder(HttpStatus.NOT_FOUND, "TARJETA_NO_ENCONTRADA", "Tarjeta no encontrada", request);
            case 409 -> responder(HttpStatus.CONFLICT, "CONFLICTO_CONCURRENCIA",
                    "La tarjeta fue modificada al mismo tiempo por otra operación, reintente", request);
            case 422 -> responder(HttpStatus.UNPROCESSABLE_ENTITY, "OPERACION_INVALIDA",
                    "tarjetas-service rechazó la acreditación", request);
            default -> responder(HttpStatus.BAD_GATEWAY, "ACREDITACION_NO_CONFIRMADA",
                    "No se pudo confirmar la acreditación en tarjetas-service", request);
        };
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
