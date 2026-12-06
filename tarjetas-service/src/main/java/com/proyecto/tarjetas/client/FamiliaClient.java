package com.proyecto.tarjetas.client;

import com.proyecto.tarjetas.exception.ServicioNoDisponibleException;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class FamiliaClient {

    private final FamiliaApi api;

    public FamiliaClient(FamiliaApi api) {
        this.api = api;
    }

    // familia-service valida el token del usuario, por eso se reenvia
    public TitularidadResponse titularidad(UUID usuarioId, String token) {
        try {
            TitularidadResponse respuesta = api.titularidad(usuarioId, "Bearer " + token);
            return respuesta != null ? respuesta : new TitularidadResponse(usuarioId, false, null, List.of());
        } catch (FeignException e) {
            log.error("No se pudo consultar familia-service para el usuario {}", usuarioId, e);
            throw new ServicioNoDisponibleException("No se pudo consultar la cuenta familiar, intente más tarde");
        }
    }
}
