package com.transporte.beneficios.dto;

import com.transporte.beneficios.entity.BeneficioAsignado;

import java.time.LocalDate;
import java.util.UUID;

public record AsignadoResponse(Long idAsignacion, Long idSolicitud, UUID idUsuario, Long idTarjeta,
                               TipoResumen tipoBeneficio, LocalDate fechaInicio, LocalDate fechaFin, String estado) {

    public static AsignadoResponse de(BeneficioAsignado a) {
        return new AsignadoResponse(a.getIdAsignacion(), a.getSolicitud().getIdSolicitud(),
                a.getSolicitud().getIdUsuario(), a.getIdTarjeta(), TipoResumen.de(a.getTipoBeneficio()),
                a.getFechaInicio(), a.getFechaFin(), a.getEstado());
    }
}
