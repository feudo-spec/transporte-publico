package com.transporte.beneficios.dto;

import com.transporte.beneficios.entity.TipoBeneficio;

import java.math.BigDecimal;

public record TipoBeneficioResponse(Integer idTipoBeneficio, String nombre, BigDecimal porcentajeDescuento,
                                    String requisitos, int vigenciaMeses, boolean activo) {

    public static TipoBeneficioResponse de(TipoBeneficio tipo) {
        return new TipoBeneficioResponse(tipo.getIdTipoBeneficio(), tipo.getNombre(), tipo.getPorcentajeDescuento(),
                tipo.getRequisitos(), tipo.getVigenciaMeses(), tipo.isActivo());
    }
}
