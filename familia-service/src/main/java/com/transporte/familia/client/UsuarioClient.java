package com.transporte.familia.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

/** URL y tiempos de espera en application.yml. */
@FeignClient(name = "usuarios-service", url = "${usuarios-service.url}")
public interface UsuarioClient {

    /** usuarios-service valida el token del usuario que hace la petición, así que se reenvía. */
    @GetMapping("/internal/usuarios/{usuarioId}")
    UsuarioResponse obtener(@PathVariable("usuarioId") UUID usuarioId,
                            @RequestHeader("Authorization") String autorizacion);
}
