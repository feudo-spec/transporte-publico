package com.proyecto.tarjetas.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_evento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvento {

    @Id
    @Column(name = "id_evento")
    private UUID idEvento;

    @Column(name = "id_tarjeta", nullable = false)
    private Long idTarjeta;

    @Column(name = "tipo_evento", nullable = false, length = 40)
    private String tipoEvento;

    @Column(name = "clave_idempotencia", nullable = false, unique = true, length = 64)
    private String claveIdempotencia;

    @Column(name = "routing_key", nullable = false, length = 60)
    private String routingKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "publicado_en")
    private Instant publicadoEn;

    public OutboxEvento(UUID idEvento, Long idTarjeta, String tipoEvento, String claveIdempotencia,
                        String routingKey, String payload) {
        this.idEvento = idEvento;
        this.idTarjeta = idTarjeta;
        this.tipoEvento = tipoEvento;
        this.claveIdempotencia = claveIdempotencia;
        this.routingKey = routingKey;
        this.payload = payload;
        this.creadoEn = Instant.now();
    }

    public void marcarPublicado() {
        this.publicadoEn = Instant.now();
    }
}
