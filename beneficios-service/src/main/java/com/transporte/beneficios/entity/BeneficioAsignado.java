package com.transporte.beneficios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "beneficio_asignado")
public class BeneficioAsignado {

    public static final String VIGENTE = "VIGENTE";
    public static final String VENCIDO = "VENCIDO";
    public static final String REVOCADO = "REVOCADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_asignacion")
    private Long idAsignacion;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", unique = true)
    private SolicitudBeneficio solicitud;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo_beneficio")
    private TipoBeneficio tipoBeneficio;

    @Column(name = "id_tarjeta", nullable = false)
    private Long idTarjeta;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;

    @Column(nullable = false, length = 15)
    private String estado;

    protected BeneficioAsignado() {
    }

    public BeneficioAsignado(SolicitudBeneficio solicitud, LocalDate fechaInicio) {
        this.solicitud = solicitud;
        this.tipoBeneficio = solicitud.getTipoBeneficio();
        this.idTarjeta = solicitud.getIdTarjeta();
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaInicio.plusMonths(tipoBeneficio.getVigenciaMeses());
        this.estado = VIGENTE;
    }

    public boolean estaVigente() {
        return VIGENTE.equals(estado);
    }

    public void vencer() {
        this.estado = VENCIDO;
    }

    public void revocar() {
        this.estado = REVOCADO;
    }

    public Long getIdAsignacion() { return idAsignacion; }
    public SolicitudBeneficio getSolicitud() { return solicitud; }
    public TipoBeneficio getTipoBeneficio() { return tipoBeneficio; }
    public Long getIdTarjeta() { return idTarjeta; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public String getEstado() { return estado; }
}
