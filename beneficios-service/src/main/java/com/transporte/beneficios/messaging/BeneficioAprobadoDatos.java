package com.transporte.beneficios.messaging;

import com.transporte.beneficios.entity.BeneficioAsignado;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record BeneficioAprobadoDatos(Long idAsignacion, Long idSolicitud, UUID idUsuario, Long idTarjeta,
                                     Integer idTipoBeneficio, String nombreBeneficio, BigDecimal porcentajeDescuento,
                                     LocalDate fechaInicio, LocalDate fechaFin) {

    public static BeneficioAprobadoDatos de(BeneficioAsignado a) {
        return new BeneficioAprobadoDatos(a.getIdAsignacion(), a.getSolicitud().getIdSolicitud(),
                a.getSolicitud().getIdUsuario(), a.getIdTarjeta(), a.getTipoBeneficio().getIdTipoBeneficio(),
                a.getTipoBeneficio().getNombre(), a.getTipoBeneficio().getPorcentajeDescuento(),
                a.getFechaInicio(), a.getFechaFin());
    }
}
