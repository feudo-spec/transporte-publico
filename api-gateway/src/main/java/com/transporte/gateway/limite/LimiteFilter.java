package com.transporte.gateway.limite;

import com.transporte.gateway.error.EscritorErrores;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

// va despues de la seguridad para poder limitar por usuario cuando hay token
@Component
@Order(0)
public class LimiteFilter implements WebFilter {

    private final LimitadorPeticiones limitador;
    private final LimiteProperties propiedades;
    private final EscritorErrores escritor;

    public LimiteFilter(LimitadorPeticiones limitador, LimiteProperties propiedades, EscritorErrores escritor) {
        this.limitador = limitador;
        this.propiedades = propiedades;
        this.escritor = escritor;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String ruta = request.getPath().value();
        if (!ruta.startsWith("/api/") || request.getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange);
        }
        if (propiedades.rutasAutenticacion().contains(ruta)) {
            return revisar(exchange, chain, "auth:" + ip(request), propiedades.autenticacionPorMinuto());
        }
        return exchange.getPrincipal()
                .filter(Authentication.class::isInstance)
                .map(p -> "usuario:" + p.getName())
                .defaultIfEmpty("ip:" + ip(request))
                .flatMap(clave -> revisar(exchange, chain, clave, propiedades.porMinuto()));
    }

    private Mono<Void> revisar(ServerWebExchange exchange, WebFilterChain chain, String clave, int limite) {
        LimitadorPeticiones.Resultado resultado = limitador.intentar(clave, limite);
        if (resultado.permitido()) {
            return chain.filter(exchange);
        }
        exchange.getResponse().getHeaders().set("Retry-After", String.valueOf(resultado.reintentarEnSegundos()));
        return escritor.escribir(exchange, HttpStatus.TOO_MANY_REQUESTS, "LIMITE_EXCEDIDO",
                "Demasiadas solicitudes, intente de nuevo en unos segundos");
    }

    // detras del Nginx del front la IP real viene en X-Forwarded-For; se toma la ultima porque es la que agrego el proxy
    private String ip(ServerHttpRequest request) {
        String reenviada = request.getHeaders().getFirst("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            String[] partes = reenviada.split(",");
            return partes[partes.length - 1].trim();
        }
        InetSocketAddress remota = request.getRemoteAddress();
        return remota != null && remota.getAddress() != null ? remota.getAddress().getHostAddress() : "desconocida";
    }
}
