package com.proyecto.recargas.repository;

import com.proyecto.recargas.entity.Recarga;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface RecargaRepository extends JpaRepository<Recarga, UUID> {

    List<Recarga> findByUsuarioIdOrderByFechaRecargaDesc(UUID usuarioId);

    List<Recarga> findByUsuarioIdOrUsuarioDestinoIdOrderByFechaRecargaDesc(UUID usuarioId, UUID usuarioDestinoId);

    /** Recargas aprobadas a las tarjetas de un usuario desde una fecha, pague quien pague. */
    @Query("select coalesce(sum(r.monto), 0) from Recarga r "
            + "where r.usuarioDestinoId = :usuario and r.estado = 'APROBADA' and r.fechaRecarga >= :desde")
    BigDecimal totalRecargadoDesde(@Param("usuario") UUID usuarioDestinoId, @Param("desde") LocalDateTime desde);
}
