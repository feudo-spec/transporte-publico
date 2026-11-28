package com.transporte.beneficios.dto;

import com.transporte.beneficios.entity.BeneficioAsignado;

import java.time.LocalDate;

public record AsignacionResumen(Long idAsignacion, LocalDate fechaInicio, LocalDate fechaFin, String estado) {

    public static AsignacionResumen de(BeneficioAsignado asignado) {
        return new AsignacionResumen(asignado.getIdAsignacion(), asignado.getFechaInicio(), asignado.getFechaFin(),
                asignado.getEstado());
    }
}
