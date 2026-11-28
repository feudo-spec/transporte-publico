package com.transporte.beneficios.messaging;

import com.transporte.beneficios.entity.BeneficioAsignado;

import java.time.LocalDate;
import java.util.UUID;

public record BeneficioVencidoDatos(Long idAsignacion, UUID idUsuario, Long idTarjeta, String motivo, LocalDate fecha) {

    public static BeneficioVencidoDatos de(BeneficioAsignado a, LocalDate fecha) {
        return new BeneficioVencidoDatos(a.getIdAsignacion(), a.getSolicitud().getIdUsuario(), a.getIdTarjeta(),
                a.getEstado(), fecha);
    }
}
