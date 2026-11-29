package com.proyecto.tarjetas.repository;

import com.proyecto.tarjetas.entity.Tarjeta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TarjetaRepository extends JpaRepository<Tarjeta, UUID> {

    Optional<Tarjeta> findByNumeroTarjeta(String numeroTarjeta);

    Optional<Tarjeta> findByIdTarjeta(Long idTarjeta);

    List<Tarjeta> findByUsuarioId(UUID usuarioId);

    boolean existsByNumeroTarjeta(String numeroTarjeta);
}
