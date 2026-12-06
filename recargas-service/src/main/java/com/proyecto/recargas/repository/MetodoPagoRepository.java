package com.proyecto.recargas.repository;

import com.proyecto.recargas.entity.MetodoPago;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MetodoPagoRepository extends JpaRepository<MetodoPago, Long> {

    List<MetodoPago> findByUsuarioId(UUID usuarioId);

    List<MetodoPago> findByUsuarioIdAndActivoTrue(UUID usuarioId);

    Optional<MetodoPago> findByUsuarioIdAndTokenPasarela(UUID usuarioId, String tokenPasarela);
}
