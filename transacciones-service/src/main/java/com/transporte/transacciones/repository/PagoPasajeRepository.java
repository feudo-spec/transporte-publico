package com.transporte.transacciones.repository;

import com.transporte.transacciones.entity.PagoPasaje;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PagoPasajeRepository extends JpaRepository<PagoPasaje, Long>, JpaSpecificationExecutor<PagoPasaje> {
}
