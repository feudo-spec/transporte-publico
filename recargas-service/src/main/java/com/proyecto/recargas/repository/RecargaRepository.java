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

    List<Recarga> findByUsuarioIdOrderByFechaSolicitudDesc(UUID usuarioId);

    List<Recarga> findByUsuarioIdOrUsuarioDestinoIdOrderByFechaSolicitudDesc(UUID usuarioId, UUID usuarioDestinoId);

    List<Recarga> findAllByOrderByFechaSolicitudDesc();

    List<Recarga> findByEstadoAndFechaSolicitudBefore(String estado, LocalDateTime antes);

    /** Lo recargado a las tarjetas de un usuario desde una fecha, pague quien pague. Las pendientes cuentan. */
    @Query("select coalesce(sum(r.monto), 0) from Recarga r "
            + "where r.usuarioDestinoId = :usuario and r.estado in ('APROBADA', 'PENDIENTE') "
            + "and r.fechaSolicitud >= :desde")
    BigDecimal totalRecargadoDesde(@Param("usuario") UUID usuarioDestinoId, @Param("desde") LocalDateTime desde);
}
