package com.transporte.beneficios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "tipo_beneficio")
public class TipoBeneficio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo_beneficio")
    private Integer idTipoBeneficio;

    @Column(nullable = false, unique = true, length = 60)
    private String nombre;

    @Column(name = "porcentaje_descuento", nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentajeDescuento;

    @Column(columnDefinition = "TEXT")
    private String requisitos;

    @Column(name = "vigencia_meses", nullable = false)
    private Short vigenciaMeses;

    @Column(nullable = false)
    private boolean activo;

    protected TipoBeneficio() {
    }

    public TipoBeneficio(String nombre, BigDecimal porcentajeDescuento, String requisitos, short vigenciaMeses) {
        this.nombre = nombre;
        this.porcentajeDescuento = porcentajeDescuento;
        this.requisitos = requisitos;
        this.vigenciaMeses = vigenciaMeses;
        this.activo = true;
    }

    public void actualizar(String nombre, BigDecimal porcentajeDescuento, String requisitos, short vigenciaMeses,
                           boolean activo) {
        this.nombre = nombre;
        this.porcentajeDescuento = porcentajeDescuento;
        this.requisitos = requisitos;
        this.vigenciaMeses = vigenciaMeses;
        this.activo = activo;
    }

    public Integer getIdTipoBeneficio() { return idTipoBeneficio; }
    public String getNombre() { return nombre; }
    public BigDecimal getPorcentajeDescuento() { return porcentajeDescuento; }
    public String getRequisitos() { return requisitos; }
    public short getVigenciaMeses() { return vigenciaMeses; }
    public boolean isActivo() { return activo; }
}
