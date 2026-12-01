package com.transporte.familia.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "miembro_grupo")
public class FamiliaUsuario {

    public static final String TITULAR = "TITULAR";
    public static final String DEPENDIENTE = "DEPENDIENTE";
    public static final Set<String> PARENTESCOS = Set.of("HIJO", "CONYUGE", "PADRE_MADRE", "HERMANO", "OTRO");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_miembro")
    private Long id;

    @Column(name = "id_grupo", nullable = false)
    private Long familiaId;

    @Column(name = "id_usuario", nullable = false, unique = true)
    private UUID usuarioId;

    @Column(length = 30)
    private String parentesco;

    @Column(name = "rol_en_grupo", nullable = false, length = 15)
    private String rolEnGrupo;

    /** null en el titular. */
    @Column(name = "limite_recarga_mes", precision = 10, scale = 2)
    private BigDecimal limiteMensualRecarga;

    @Column(name = "fecha_alta", nullable = false)
    private LocalDate fechaAlta;

    protected FamiliaUsuario() {
    }

    private FamiliaUsuario(Long familiaId, UUID usuarioId, String rolEnGrupo, String parentesco,
                           BigDecimal limiteMensualRecarga) {
        this.familiaId = familiaId;
        this.usuarioId = usuarioId;
        this.rolEnGrupo = rolEnGrupo;
        this.parentesco = parentesco;
        this.limiteMensualRecarga = limiteMensualRecarga;
        this.fechaAlta = LocalDate.now();
    }

    public static FamiliaUsuario titular(Long familiaId, UUID usuarioId) {
        return new FamiliaUsuario(familiaId, usuarioId, TITULAR, null, null);
    }

    public static FamiliaUsuario dependiente(Long familiaId, UUID usuarioId, String parentesco,
                                             BigDecimal limiteMensualRecarga) {
        return new FamiliaUsuario(familiaId, usuarioId, DEPENDIENTE, parentesco, limiteMensualRecarga);
    }

    public void cambiarLimite(BigDecimal limiteMensualRecarga) {
        this.limiteMensualRecarga = limiteMensualRecarga;
    }

    public boolean isEsTitular() {
        return TITULAR.equals(rolEnGrupo);
    }

    public Long getId() { return id; }
    public Long getFamiliaId() { return familiaId; }
    public UUID getUsuarioId() { return usuarioId; }
    public String getParentesco() { return parentesco; }
    public String getRolEnGrupo() { return rolEnGrupo; }
    public BigDecimal getLimiteMensualRecarga() { return limiteMensualRecarga; }
    public LocalDate getFechaAlta() { return fechaAlta; }
}
