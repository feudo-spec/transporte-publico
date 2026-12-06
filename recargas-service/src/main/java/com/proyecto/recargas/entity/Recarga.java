package com.proyecto.recargas.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "recarga")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Recarga {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String APROBADA = "APROBADA";
    public static final String RECHAZADA = "RECHAZADA";

    // se genera en el servicio porque se usa como clave de idempotencia en PayPal y en tarjetas
    @Id
    @Column(name = "id_recarga")
    private UUID id;

    @Column(name = "id_tarjeta", nullable = false)
    private Long tarjetaId;

    @Column(name = "id_usuario", nullable = false)
    private UUID usuarioId;

    /** Dueño de la tarjeta recargada (puede no ser quien paga). Base del límite familiar. */
    @Column(name = "id_usuario_destino")
    private UUID usuarioDestinoId;

    // se conoce cuando el usuario aprueba el pago en PayPal
    @Column(name = "id_metodo_pago")
    private Long metodoPagoId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false, length = 15)
    private String estado;

    @Column(name = "id_orden_pasarela", unique = true, length = 80)
    private String idOrdenPasarela;

    // id de la captura en PayPal; si tiene valor el cobro ya se hizo
    @Column(name = "referencia_pasarela", unique = true, length = 80)
    private String referenciaPasarela;

    @Column(name = "motivo_rechazo")
    private String motivoRechazo;

    @Column(name = "fecha_solicitud", nullable = false, updatable = false)
    private LocalDateTime fechaSolicitud;

    @Column(name = "fecha_confirmacion")
    private LocalDateTime fechaConfirmacion;
}
