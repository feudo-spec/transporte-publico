package com.transporte.gateway.security;

import com.transporte.gateway.error.EscritorErrores;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class ErrorSeguridadHandler implements ServerAuthenticationEntryPoint {

    private final EscritorErrores escritor;

    public ErrorSeguridadHandler(EscritorErrores escritor) {
        this.escritor = escritor;
    }

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
        return escritor.escribir(exchange, HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO",
                "Token ausente, vencido o inválido");
    }
}
