package com.transporte.beneficios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "solicitud_beneficio")
public class SolicitudBeneficio {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String APROBADA = "APROBADA";
    public static final String RECHAZADA = "RECHAZADA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud")
    private Long idSolicitud;

    @Column(name = "id_usuario", nullable = false)
    private UUID idUsuario;

    @Column(name = "id_tarjeta", nullable = false)
    private Long idTarjeta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo_beneficio")
    private TipoBeneficio tipoBeneficio;

    // nombre del archivo guardado en la carpeta de documentos
    @Column(name = "documento_soporte_url", nullable = false, length = 255)
    private String documentoSoporteUrl;

    @Column(nullable = false, length = 15)
    private String estado;

    @Column(name = "id_revisor")
    private UUID idRevisor;

    @Column(name = "motivo_rechazo", length = 200)
    private String motivoRechazo;

    @Column(name = "fecha_solicitud", nullable = false)
    private Instant fechaSolicitud;

    @Column(name = "fecha_resolucion")
    private Instant fechaResolucion;

    protected SolicitudBeneficio() {
    }

    public SolicitudBeneficio(UUID idUsuario, Long idTarjeta, TipoBeneficio tipoBeneficio, String documentoSoporteUrl,
                              Instant fechaSolicitud) {
        this.idUsuario = idUsuario;
        this.idTarjeta = idTarjeta;
        this.tipoBeneficio = tipoBeneficio;
        this.documentoSoporteUrl = documentoSoporteUrl;
        this.estado = PENDIENTE;
        this.fechaSolicitud = fechaSolicitud;
    }

    public boolean estaPendiente() {
        return PENDIENTE.equals(estado);
    }

    public void aprobar(UUID idRevisor, Instant fecha) {
        this.estado = APROBADA;
        this.idRevisor = idRevisor;
        this.fechaResolucion = fecha;
    }

    public void rechazar(UUID idRevisor, String motivo, Instant fecha) {
        this.estado = RECHAZADA;
        this.idRevisor = idRevisor;
        this.motivoRechazo = motivo;
        this.fechaResolucion = fecha;
    }

    public Long getIdSolicitud() { return idSolicitud; }
    public UUID getIdUsuario() { return idUsuario; }
    public Long getIdTarjeta() { return idTarjeta; }
    public TipoBeneficio getTipoBeneficio() { return tipoBeneficio; }
    public String getDocumentoSoporteUrl() { return documentoSoporteUrl; }
    public String getEstado() { return estado; }
    public UUID getIdRevisor() { return idRevisor; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public Instant getFechaSolicitud() { return fechaSolicitud; }
    public Instant getFechaResolucion() { return fechaResolucion; }
}
