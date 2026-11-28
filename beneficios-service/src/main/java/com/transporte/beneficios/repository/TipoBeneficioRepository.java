package com.transporte.beneficios.repository;

import com.transporte.beneficios.entity.TipoBeneficio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TipoBeneficioRepository extends JpaRepository<TipoBeneficio, Integer> {

    List<TipoBeneficio> findAllByOrderByNombre();

    List<TipoBeneficio> findByActivoTrueOrderByNombre();

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdTipoBeneficioNot(String nombre, Integer idTipoBeneficio);
}
