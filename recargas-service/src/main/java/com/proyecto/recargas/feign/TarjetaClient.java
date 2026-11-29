package com.proyecto.recargas.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.UUID;

@FeignClient(name = "tarjetas-service", url = "${tarjetas-service.url}")
public interface TarjetaClient {

    @GetMapping("/internal/tarjetas/{id}")
    TarjetaDuenoResponse obtener(@PathVariable("id") UUID id);

    /** La cabecera X-Internal-Key se configura en application.yml (defaultRequestHeaders). */
    @PostMapping("/internal/tarjetas/acreditar")
    AcreditarResponse acreditar(@RequestBody AcreditarRequest request);
}
