package com.proyecto.tarjetas.repository;

import com.proyecto.tarjetas.entity.Tarjeta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TarjetaRepository extends JpaRepository<Tarjeta, Long> {

    Optional<Tarjeta> findByNumeroTarjeta(String numeroTarjeta);

    List<Tarjeta> findByUsuarioId(UUID usuarioId);

    List<Tarjeta> findByUsuarioIdIn(List<UUID> usuarioIds);

    boolean existsByNumeroTarjeta(String numeroTarjeta);
}
