package com.proyecto.tarjetas.client;

import com.proyecto.tarjetas.exception.ServicioNoDisponibleException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class FamiliaClient {

    private final RestClient restClient;

    public FamiliaClient(@Value("${familia-service.url}") String url) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public TitularidadResponse titularidad(UUID usuarioId, String token) {
        try {
            TitularidadResponse respuesta = restClient.get()
                    .uri("/internal/familia/titular/{id}", usuarioId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(TitularidadResponse.class);
            return respuesta != null ? respuesta : new TitularidadResponse(usuarioId, false, null, List.of());
        } catch (RestClientException e) {
            log.error("No se pudo consultar familia-service para el usuario {}", usuarioId, e);
            throw new ServicioNoDisponibleException("No se pudo consultar la cuenta familiar, intente más tarde");
        }
    }
}
