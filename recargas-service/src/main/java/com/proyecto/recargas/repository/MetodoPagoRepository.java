package com.proyecto.recargas.repository;

import com.proyecto.recargas.entity.MetodoPago;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MetodoPagoRepository extends JpaRepository<MetodoPago, UUID> {

    List<MetodoPago> findByUsuarioId(UUID usuarioId);

    List<MetodoPago> findByUsuarioIdAndActivoTrue(UUID usuarioId);
}
