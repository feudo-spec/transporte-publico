package com.transporte.transacciones.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "pago_pasaje")
public class PagoPasaje {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago")
    private Long idPago;

    @OneToOne(optional = false)
    @JoinColumn(name = "id_transaccion", nullable = false, unique = true)
    private Transaccion transaccion;

    @Column(length = 10)
    private String sistema;

    @Column(name = "estacion_ruta", length = 80)
    private String estacionRuta;

    @Column(name = "tarifa_base", nullable = false, precision = 6, scale = 2)
    private BigDecimal tarifaBase;

    @Column(name = "descuento_aplicado", nullable = false, precision = 6, scale = 2)
    private BigDecimal descuentoAplicado;

    @Column(name = "monto_cobrado", nullable = false, precision = 6, scale = 2)
    private BigDecimal montoCobrado;

    protected PagoPasaje() {
    }

    public PagoPasaje(Transaccion transaccion, String sistema, String estacionRuta, BigDecimal tarifaBase,
                      BigDecimal descuentoAplicado, BigDecimal montoCobrado) {
        this.transaccion = transaccion;
        this.sistema = sistema;
        this.estacionRuta = estacionRuta;
        this.tarifaBase = tarifaBase;
        this.descuentoAplicado = descuentoAplicado;
        this.montoCobrado = montoCobrado;
    }

    public Long getIdPago() { return idPago; }
    public Transaccion getTransaccion() { return transaccion; }
    public String getSistema() { return sistema; }
    public String getEstacionRuta() { return estacionRuta; }
    public BigDecimal getTarifaBase() { return tarifaBase; }
    public BigDecimal getDescuentoAplicado() { return descuentoAplicado; }
    public BigDecimal getMontoCobrado() { return montoCobrado; }
}
