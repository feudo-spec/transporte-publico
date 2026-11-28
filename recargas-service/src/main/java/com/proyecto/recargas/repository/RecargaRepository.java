package com.proyecto.recargas.repository;

import com.proyecto.recargas.entity.Recarga;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RecargaRepository extends JpaRepository<Recarga, UUID> {

    List<Recarga> findByUsuarioIdOrderByFechaRecargaDesc(UUID usuarioId);
}
