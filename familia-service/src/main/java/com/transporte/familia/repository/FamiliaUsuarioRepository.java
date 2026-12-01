package com.transporte.familia.repository;

import com.transporte.familia.entity.FamiliaUsuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FamiliaUsuarioRepository extends JpaRepository<FamiliaUsuario, Long> {

    List<FamiliaUsuario> findByFamiliaIdOrderById(Long familiaId);

    Optional<FamiliaUsuario> findByUsuarioIdAndRolEnGrupo(UUID usuarioId, String rolEnGrupo);

    boolean existsByUsuarioId(UUID usuarioId);

    Optional<FamiliaUsuario> findByUsuarioId(UUID usuarioId);

    Optional<FamiliaUsuario> findByFamiliaIdAndUsuarioId(Long familiaId, UUID usuarioId);
}
