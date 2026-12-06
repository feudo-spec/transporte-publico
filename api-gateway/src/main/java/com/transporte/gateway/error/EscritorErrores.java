package com.transporte.gateway.error;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

@Component
public class EscritorErrores {

    private final ObjectMapper objectMapper;

    public EscritorErrores(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Mono<Void> escribir(ServerWebExchange exchange, HttpStatus status, String codigo, String mensaje) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.empty();
        }
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        ErrorResponse error = ErrorResponse.de(codigo, mensaje, exchange.getRequest().getPath().value());
        DataBuffer cuerpo = response.bufferFactory().wrap(objectMapper.writeValueAsBytes(error));
        return response.writeWith(Mono.just(cuerpo));
    }
}
