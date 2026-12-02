package com.proyecto.tarjetas.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "familia-service", url = "${familia-service.url}")
public interface FamiliaApi {

    @GetMapping("/internal/familia/titular/{usuarioId}")
    TitularidadResponse titularidad(@PathVariable("usuarioId") UUID usuarioId,
                                    @RequestHeader(HttpHeaders.AUTHORIZATION) String autorizacion);
}
