package com.proyecto.tarjetas.repository;

import com.proyecto.tarjetas.entity.OutboxEvento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxEventoRepository extends JpaRepository<OutboxEvento, UUID> {

    Optional<OutboxEvento> findByClaveIdempotencia(String claveIdempotencia);

    List<OutboxEvento> findTop50ByPublicadoEnIsNullOrderByCreadoEn();
}
