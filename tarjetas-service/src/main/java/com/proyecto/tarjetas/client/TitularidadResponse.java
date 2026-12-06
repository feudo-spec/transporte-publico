package com.proyecto.tarjetas.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TitularidadResponse(UUID usuarioId, boolean esTitular, Long familiaId, List<UUID> dependientes) {

    public boolean esTitularDe(UUID otroUsuario) {
        return esTitular && dependientes != null && dependientes.contains(otroUsuario);
    }
}
