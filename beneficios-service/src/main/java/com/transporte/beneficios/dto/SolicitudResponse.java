package com.transporte.beneficios.dto;

import com.transporte.beneficios.entity.BeneficioAsignado;
import com.transporte.beneficios.entity.SolicitudBeneficio;

import java.time.Instant;
import java.util.UUID;

public record SolicitudResponse(Long idSolicitud, UUID idUsuario, Long idTarjeta, TipoResumen tipoBeneficio,
                                String estado, String documentoUrl, UUID idRevisor, String motivoRechazo,
                                Instant fechaSolicitud, Instant fechaResolucion, AsignacionResumen asignacion) {

    public static SolicitudResponse de(SolicitudBeneficio s, BeneficioAsignado asignado) {
        return new SolicitudResponse(s.getIdSolicitud(), s.getIdUsuario(), s.getIdTarjeta(),
                TipoResumen.de(s.getTipoBeneficio()), s.getEstado(),
                "/api/beneficios/solicitudes/" + s.getIdSolicitud() + "/documento", s.getIdRevisor(),
                s.getMotivoRechazo(), s.getFechaSolicitud(), s.getFechaResolucion(),
                asignado == null ? null : AsignacionResumen.de(asignado));
    }
}
