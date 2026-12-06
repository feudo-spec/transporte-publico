package com.transporte.beneficios.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "tarjetas-service", url = "${tarjetas.url}")
public interface TarjetasApi {

    @GetMapping("/api/tarjetas/{idTarjeta}")
    TarjetaInfo obtener(@PathVariable("idTarjeta") Long idTarjeta,
                        @RequestHeader(HttpHeaders.AUTHORIZATION) String autorizacion);
}
