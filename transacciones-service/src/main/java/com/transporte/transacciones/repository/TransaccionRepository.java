package com.transporte.transacciones.repository;

import com.transporte.transacciones.entity.Transaccion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TransaccionRepository extends JpaRepository<Transaccion, Long>, JpaSpecificationExecutor<Transaccion> {

    boolean existsByIdOperacion(UUID idOperacion);

    // los eventos llegan en el orden en que tarjetas los publica, por eso se compara por id y no por fecha
    @Query("""
            select max(t.idTransaccion) from Transaccion t
            where t.idTarjeta = :idTarjeta and t.idUsuario is not null and t.idUsuario <> :idUsuario
            """)
    Optional<Long> ultimoMovimientoDeOtroDueno(@Param("idTarjeta") Long idTarjeta,
                                                  @Param("idUsuario") UUID idUsuario);
}
