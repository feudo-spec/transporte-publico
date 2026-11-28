package com.transporte.beneficios.repository;

import com.transporte.beneficios.entity.SolicitudBeneficio;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SolicitudBeneficioRepository extends JpaRepository<SolicitudBeneficio, Long> {

    boolean existsByIdTarjetaAndEstado(Long idTarjeta, String estado);

    List<SolicitudBeneficio> findByIdUsuarioOrderByFechaSolicitudDesc(UUID idUsuario);

    Page<SolicitudBeneficio> findByEstado(String estado, Pageable pageable);
}
