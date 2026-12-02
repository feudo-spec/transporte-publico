package com.transporte.transacciones.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "tarjetas-service", url = "${tarjetas-service.url}")
public interface TarjetasClient {

    @GetMapping("/api/tarjetas/{idTarjeta}")
    TarjetaInfo obtener(@PathVariable("idTarjeta") Long idTarjeta,
                        @RequestHeader(HttpHeaders.AUTHORIZATION) String autorizacion);
}
