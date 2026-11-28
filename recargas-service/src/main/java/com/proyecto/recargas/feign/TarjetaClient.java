package com.proyecto.recargas.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "tarjetas-service", url = "${tarjetas-service.url}")
public interface TarjetaClient {

    @PostMapping("/api/tarjetas/acreditar")
    AcreditarResponse acreditar(@RequestBody AcreditarRequest request);
}
