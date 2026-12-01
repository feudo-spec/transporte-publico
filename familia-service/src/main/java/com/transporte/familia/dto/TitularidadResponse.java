package com.transporte.familia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

@Schema(description = "Titularidad de un usuario, para otros microservicios")
public record TitularidadResponse(
        UUID usuarioId,
        boolean esTitular,
        @Schema(description = "null si no es titular") Long familiaId,
        @Schema(description = "Miembros sin contar al titular; vacío si no es titular") List<UUID> dependientes) {
}
