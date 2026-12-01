package com.transporte.familia.dto;

import com.transporte.familia.entity.Familia;
import com.transporte.familia.entity.FamiliaUsuario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record FamiliaResponse(Long id, String nombre, String estado, Instant fechaCreacion, UUID titularId,
                              List<Miembro> miembros) {

    public record Miembro(Long id, UUID usuarioId, boolean esTitular, String rolEnGrupo, String parentesco,
                          BigDecimal limiteMensualRecarga, LocalDate fechaAlta) {
    }

    public static FamiliaResponse de(Familia familia, List<FamiliaUsuario> usuarios) {
        List<Miembro> miembros = usuarios.stream()
                .map(u -> new Miembro(u.getId(), u.getUsuarioId(), u.isEsTitular(), u.getRolEnGrupo(),
                        u.getParentesco(), u.getLimiteMensualRecarga(), u.getFechaAlta()))
                .toList();
        return new FamiliaResponse(familia.getId(), familia.getNombre(), familia.getEstado(),
                familia.getFechaCreacion(), familia.getTitularId(), miembros);
    }
}
