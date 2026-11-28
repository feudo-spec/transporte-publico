package com.transporte.beneficios.dto;

import com.transporte.beneficios.entity.TipoBeneficio;

import java.math.BigDecimal;

public record TipoResumen(Integer idTipoBeneficio, String nombre, BigDecimal porcentajeDescuento) {

    public static TipoResumen de(TipoBeneficio tipo) {
        return new TipoResumen(tipo.getIdTipoBeneficio(), tipo.getNombre(), tipo.getPorcentajeDescuento());
    }
}
