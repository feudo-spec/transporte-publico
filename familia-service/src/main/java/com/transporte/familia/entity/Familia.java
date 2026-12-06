package com.transporte.familia.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "grupo_familiar")
public class Familia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_grupo")
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(name = "id_usuario_titular", nullable = false)
    private UUID titularId;

    @Column(nullable = false, length = 15)
    private String estado;

    @CreationTimestamp
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private Instant fechaCreacion;

    protected Familia() {
    }

    public Familia(String nombre, UUID titularId) {
        this.nombre = nombre;
        this.titularId = titularId;
        this.estado = "ACTIVO";
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public UUID getTitularId() { return titularId; }
    public String getEstado() { return estado; }
    public Instant getFechaCreacion() { return fechaCreacion; }
}
