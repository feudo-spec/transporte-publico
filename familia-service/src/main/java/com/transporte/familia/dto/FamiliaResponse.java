package com.transporte.familia.dto;

import com.transporte.familia.entity.Familia;
import com.transporte.familia.entity.FamiliaUsuario;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record FamiliaResponse(Long id, String nombre, Instant fechaCreacion, UUID titularId,
                              List<Miembro> miembros) {

    public record Miembro(Long id, UUID usuarioId, boolean esTitular, BigDecimal limiteMensualRecarga) {
    }

    public static FamiliaResponse de(Familia familia, List<FamiliaUsuario> usuarios) {
        UUID titularId = usuarios.stream()
                .filter(FamiliaUsuario::isEsTitular)
                .map(FamiliaUsuario::getUsuarioId)
                .findFirst()
                .orElse(null);
        List<Miembro> miembros = usuarios.stream()
                .map(u -> new Miembro(u.getId(), u.getUsuarioId(), u.isEsTitular(),
                        u.getLimiteMensualRecarga()))
                .toList();
        return new FamiliaResponse(familia.getId(), familia.getNombre(), familia.getFechaCreacion(),
                titularId, miembros);
    }
}
