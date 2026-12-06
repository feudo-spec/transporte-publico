package com.proyecto.recargas.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "familia-service", url = "${familia-service.url}")
public interface FamiliaClient {

    /** familia-service valida el token del usuario, así que se reenvía. */
    @GetMapping("/internal/familia/miembros/{usuarioId}")
    MiembroFamiliarResponse miembro(@PathVariable("usuarioId") UUID usuarioId,
                                    @RequestHeader("Authorization") String autorizacion);

    @GetMapping("/internal/familia/titular/{usuarioId}")
    TitularidadResponse titularidad(@PathVariable("usuarioId") UUID usuarioId,
                                    @RequestHeader("Authorization") String autorizacion);
}
