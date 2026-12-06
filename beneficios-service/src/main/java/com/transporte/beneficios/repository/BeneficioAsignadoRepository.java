package com.transporte.beneficios.repository;

import com.transporte.beneficios.entity.BeneficioAsignado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BeneficioAsignadoRepository extends JpaRepository<BeneficioAsignado, Long>,
        JpaSpecificationExecutor<BeneficioAsignado> {

    boolean existsByIdTarjetaAndEstado(Long idTarjeta, String estado);

    List<BeneficioAsignado> findByIdTarjetaAndEstado(Long idTarjeta, String estado);

    Optional<BeneficioAsignado> findBySolicitudIdSolicitud(Long idSolicitud);

    List<BeneficioAsignado> findBySolicitudIdUsuarioOrderByFechaInicioDesc(UUID idUsuario);

    List<BeneficioAsignado> findByEstadoAndFechaFinBefore(String estado, LocalDate fecha);
}
