package com.transporte.familia.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

/** URL y tiempos de espera en application.yml. */
@FeignClient(name = "usuarios-service", url = "${usuarios-service.url}")
public interface UsuarioClient {

    /** usuarios-service valida el token del usuario que hace la petición, así que se reenvía. */
    @GetMapping("/internal/usuarios")
    List<UsuarioResponse> buscarPorIds(@RequestParam("ids") List<UUID> ids,
                                       @RequestHeader("Authorization") String autorizacion);

    @GetMapping("/internal/usuarios/cedula/{cedula}")
    UsuarioResponse buscarPorCedula(@PathVariable("cedula") String cedula,
                                    @RequestHeader("Authorization") String autorizacion);
}
