package com.proyecto.tarjetas.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "tarjetas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tarjeta {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Generated(event = EventType.INSERT)
    @Column(name = "id_tarjeta", unique = true, insertable = false, updatable = false,
            columnDefinition = "bigserial")
    private Long idTarjeta;

    @Column(name = "numero_tarjeta", nullable = false, unique = true, length = 50)
    private String numeroTarjeta;

    @Column(name = "usuario_id")
    private UUID usuarioId;

    @Column(precision = 10, scale = 2)
    private BigDecimal saldo;

    @Column(length = 20)
    private String estado;

    @Column(name = "porcentaje_descuento", precision = 5, scale = 2)
    private BigDecimal porcentajeDescuento;

    /** Bloqueo optimista: evita pérdida de saldo en operaciones concurrentes. */
    @Version
    private Integer version;
}
