package com.transporte.familia.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "familia_usuarios")
public class FamiliaUsuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "familia_id", nullable = false)
    private Long familiaId;

    @Column(name = "usuario_id", nullable = false, unique = true)
    private UUID usuarioId;

    @Column(name = "es_titular", nullable = false)
    private boolean esTitular;

    /** null en el titular. */
    @Column(name = "limite_mensual_recarga", precision = 10, scale = 2)
    private BigDecimal limiteMensualRecarga;

    protected FamiliaUsuario() {
    }

    private FamiliaUsuario(Long familiaId, UUID usuarioId, boolean esTitular, BigDecimal limiteMensualRecarga) {
        this.familiaId = familiaId;
        this.usuarioId = usuarioId;
        this.esTitular = esTitular;
        this.limiteMensualRecarga = limiteMensualRecarga;
    }

    public static FamiliaUsuario titular(Long familiaId, UUID usuarioId) {
        return new FamiliaUsuario(familiaId, usuarioId, true, null);
    }

    public static FamiliaUsuario dependiente(Long familiaId, UUID usuarioId, BigDecimal limiteMensualRecarga) {
        return new FamiliaUsuario(familiaId, usuarioId, false, limiteMensualRecarga);
    }

    public void cambiarLimite(BigDecimal limiteMensualRecarga) {
        this.limiteMensualRecarga = limiteMensualRecarga;
    }

    public Long getId() { return id; }
    public Long getFamiliaId() { return familiaId; }
    public UUID getUsuarioId() { return usuarioId; }
    public boolean isEsTitular() { return esTitular; }
    public BigDecimal getLimiteMensualRecarga() { return limiteMensualRecarga; }
}
