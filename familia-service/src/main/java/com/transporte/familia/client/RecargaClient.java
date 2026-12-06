package com.transporte.familia.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

@FeignClient(name = "recargas-service", url = "${recargas-service.url}")
public interface RecargaClient {

    @GetMapping("/internal/recargas/recargado-mes")
    List<RecargadoMesResponse> recargadoMes(@RequestParam("usuarios") List<UUID> usuarios,
                                            @RequestHeader("Authorization") String autorizacion);
}
