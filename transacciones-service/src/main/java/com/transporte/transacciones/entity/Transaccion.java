package com.transporte.transacciones.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transaccion")
public class Transaccion {

    public static final String RECARGA = "RECARGA";
    public static final String PASAJE = "PASAJE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_transaccion")
    private Long idTransaccion;

    @Column(name = "id_operacion", nullable = false, unique = true)
    private UUID idOperacion;

    @Column(name = "id_tarjeta", nullable = false)
    private Long idTarjeta;

    @Column(name = "id_usuario")
    private UUID idUsuario;

    @Column(nullable = false, length = 15)
    private String tipo;

    @Column(nullable = false, length = 10)
    private String naturaleza;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(name = "saldo_resultante", nullable = false, precision = 10, scale = 2)
    private BigDecimal saldoResultante;

    @Column(name = "id_referencia", nullable = false, length = 64)
    private String idReferencia;

    @Column(name = "fecha_hora", nullable = false)
    private Instant fechaHora;

    @OneToOne(mappedBy = "transaccion", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
    private PagoPasaje pagoPasaje;

    protected Transaccion() {
    }

    public Transaccion(UUID idOperacion, Long idTarjeta, UUID idUsuario, String tipo, String naturaleza,
                       BigDecimal monto, BigDecimal saldoResultante, String idReferencia, Instant fechaHora) {
        this.idOperacion = idOperacion;
        this.idTarjeta = idTarjeta;
        this.idUsuario = idUsuario;
        this.tipo = tipo;
        this.naturaleza = naturaleza;
        this.monto = monto;
        this.saldoResultante = saldoResultante;
        this.idReferencia = idReferencia;
        this.fechaHora = fechaHora;
    }

    public void agregarPago(PagoPasaje pago) {
        this.pagoPasaje = pago;
    }

    public Long getIdTransaccion() { return idTransaccion; }
    public UUID getIdOperacion() { return idOperacion; }
    public Long getIdTarjeta() { return idTarjeta; }
    public UUID getIdUsuario() { return idUsuario; }
    public String getTipo() { return tipo; }
    public String getNaturaleza() { return naturaleza; }
    public BigDecimal getMonto() { return monto; }
    public BigDecimal getSaldoResultante() { return saldoResultante; }
    public String getIdReferencia() { return idReferencia; }
    public Instant getFechaHora() { return fechaHora; }
    public PagoPasaje getPagoPasaje() { return pagoPasaje; }
}
