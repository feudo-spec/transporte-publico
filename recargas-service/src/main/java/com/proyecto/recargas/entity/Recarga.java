package com.proyecto.recargas.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "recargas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Recarga {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tarjeta_id", nullable = false)
    private Long tarjetaId;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    /** Dueño de la tarjeta recargada (puede no ser quien paga). Base del límite familiar. */
    @Column(name = "usuario_destino_id")
    private UUID usuarioDestinoId;

    @Column(name = "metodo_pago_id", nullable = false)
    private UUID metodoPagoId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(length = 20)
    private String estado;

    @Column(name = "referencia_pago", unique = true, length = 100)
    private String referenciaPago;

    @CreationTimestamp
    @Column(name = "fecha_recarga", updatable = false)
    private LocalDateTime fechaRecarga;
}
