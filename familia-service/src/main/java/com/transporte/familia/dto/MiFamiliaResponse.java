package com.transporte.familia.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// igual que FamiliaResponse pero cada miembro trae nombre, cedula y lo recargado este mes (solo dependientes)
public record MiFamiliaResponse(Long id, String nombre, String estado, Instant fechaCreacion, UUID titularId,
                                List<Miembro> miembros) {

    public record Miembro(Long id, UUID usuarioId, boolean esTitular, String rolEnGrupo, String parentesco,
                          BigDecimal limiteMensualRecarga, LocalDate fechaAlta, String nombre, String cedula,
                          BigDecimal recargadoEsteMes) {
    }
}
