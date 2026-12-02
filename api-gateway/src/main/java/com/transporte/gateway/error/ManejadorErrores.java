package com.transporte.gateway.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.util.concurrent.TimeoutException;

// errores que genera la propia Gateway: ruta que no existe o servicio caido
@Component
@Order(-2)
public class ManejadorErrores implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    private final EscritorErrores escritor;

    public ManejadorErrores(EscritorErrores escritor) {
        this.escritor = escritor;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (ex instanceof ResponseStatusException e && e.getStatusCode().value() == 404) {
            return escritor.escribir(exchange, HttpStatus.NOT_FOUND, "NO_ENCONTRADO", "El recurso no existe");
        }
        if (esServicioCaido(ex)) {
            log.warn("No responde el servicio de {}: {}", exchange.getRequest().getPath(), ex.getMessage());
            return escritor.escribir(exchange, HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE",
                    "El servicio no está disponible en este momento, intente más tarde");
        }
        log.error("Error inesperado en {}", exchange.getRequest().getPath(), ex);
        return escritor.escribir(exchange, HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO",
                "Ocurrió un error inesperado");
    }

    private boolean esServicioCaido(Throwable ex) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof ConnectException || causa instanceof TimeoutException
                    || causa instanceof org.springframework.cloud.gateway.support.TimeoutException) {
                return true;
            }
            if (causa instanceof ResponseStatusException e && e.getStatusCode().value() == 504) {
                return true;
            }
        }
        return false;
    }
}
