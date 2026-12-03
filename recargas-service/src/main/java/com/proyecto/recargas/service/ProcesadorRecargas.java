package com.proyecto.recargas.service;

import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.feign.AcreditarRequest;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.pasarela.PasarelaNoDisponibleException;
import com.proyecto.recargas.pasarela.PaypalClient;
import com.proyecto.recargas.pasarela.ResultadoCobro;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

// captura en PayPal la orden que el usuario aprobo y acredita en tarjetas; si algo no responde la recarga
// queda PENDIENTE y se reintenta. Repetir cualquiera de los dos pasos no duplica nada porque PayPal y tarjetas
// reciben el id de la recarga
@Slf4j
@Component
@RequiredArgsConstructor
public class ProcesadorRecargas {

    // lo que dura una orden de PayPal sin aprobar antes de darla por perdida
    static final int HORAS_PARA_APROBAR = 3;

    private final RecargaRepository recargaRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final PaypalClient paypal;
    private final TarjetaClient tarjetaClient;

    public Recarga procesar(Recarga recarga) {
        if (!Recarga.PENDIENTE.equals(recarga.getEstado())) {
            return recarga;
        }
        if (recarga.getReferenciaPasarela() == null && !cobrar(recarga)) {
            return recarga;
        }
        acreditar(recarga);
        return recarga;
    }

    // revisa tambien las que el usuario aprobo en PayPal pero no volvio a la pagina
    @Scheduled(fixedDelayString = "${recargas.reintento-ms:60000}", initialDelay = 30000)
    public void reintentarPendientes() {
        for (Recarga recarga : recargaRepository.findByEstadoAndFechaSolicitudBefore(
                Recarga.PENDIENTE, LocalDateTime.now().minusMinutes(2))) {
            try {
                procesar(recarga);
            } catch (RuntimeException e) {
                log.error("Falló el reintento de la recarga {}", recarga.getId(), e);
            }
        }
    }

    public void rechazar(Recarga recarga, String motivo) {
        recarga.setEstado(Recarga.RECHAZADA);
        recarga.setMotivoRechazo(motivo);
        recarga.setFechaConfirmacion(LocalDateTime.now());
        recargaRepository.save(recarga);
    }

    private boolean cobrar(Recarga recarga) {
        if (recarga.getIdOrdenPasarela() == null) {
            rechazar(recarga, "No se llegó a crear la orden en PayPal");
            return false;
        }
        ResultadoCobro cobro;
        try {
            cobro = paypal.capturar(recarga.getId(), recarga.getIdOrdenPasarela());
        } catch (PasarelaNoDisponibleException e) {
            log.warn("Recarga {} pendiente, PayPal no respondió: {}", recarga.getId(), e.getMessage());
            return false;
        }
        switch (cobro.estado()) {
            case SIN_APROBAR -> {
                if (recarga.getFechaSolicitud().isBefore(LocalDateTime.now().minusHours(HORAS_PARA_APROBAR))) {
                    rechazar(recarga, "El pago no se aprobó en PayPal a tiempo");
                }
                return false;
            }
            case RECHAZADO -> {
                log.info("Recarga {} rechazada: {}", recarga.getId(), cobro.motivo());
                rechazar(recarga, cobro.motivo());
                return false;
            }
            default -> {
                recarga.setReferenciaPasarela(cobro.referencia());
                recarga.setMetodoPagoId(metodoDelPagador(recarga, cobro.pagador()).getId());
                recargaRepository.save(recarga);
                return true;
            }
        }
    }

    // la cuenta PayPal con la que pago queda como metodo de pago del usuario
    private MetodoPago metodoDelPagador(Recarga recarga, ResultadoCobro.Pagador pagador) {
        MetodoPago metodo = metodoPagoRepository
                .findByUsuarioIdAndTokenPasarela(recarga.getUsuarioId(), pagador.id())
                .orElseGet(() -> MetodoPago.builder()
                        .usuarioId(recarga.getUsuarioId())
                        .tipo("PAYPAL")
                        .tokenPasarela(pagador.id())
                        .build());
        metodo.setAlias(pagador.correo());
        metodo.setActivo(true);
        try {
            return metodoPagoRepository.saveAndFlush(metodo);
        } catch (DataIntegrityViolationException e) {
            // otro hilo lo creo al mismo tiempo
            return metodoPagoRepository.findByUsuarioIdAndTokenPasarela(recarga.getUsuarioId(), pagador.id())
                    .orElseThrow(() -> e);
        }
    }

    private void acreditar(Recarga recarga) {
        try {
            tarjetaClient.acreditar(new AcreditarRequest(recarga.getTarjetaId(), recarga.getMonto(),
                    recarga.getId().toString()));
        } catch (FeignException e) {
            if (esDefinitivo(e)) {
                reembolsar(recarga, e);
            } else {
                log.warn("Recarga {} cobrada pero pendiente de acreditar (tarjetas respondió {})",
                        recarga.getId(), e.status());
            }
            return;
        }
        recarga.setEstado(Recarga.APROBADA);
        recarga.setFechaConfirmacion(LocalDateTime.now());
        recargaRepository.save(recarga);
    }

    // tarjetas no va a aceptar nunca la acreditacion (tarjeta vencida o bloqueada), asi que se devuelve el dinero
    private void reembolsar(Recarga recarga, FeignException e) {
        try {
            paypal.reembolsar(recarga.getId(), recarga.getReferenciaPasarela());
        } catch (RuntimeException ex) {
            log.error("Recarga {} cobrada y sin acreditar, no se pudo reembolsar todavía", recarga.getId(), ex);
            return;
        }
        rechazar(recarga, "No se pudo acreditar el saldo (tarjetas respondió " + e.status()
                + "); el cobro se reembolsó en PayPal");
    }

    private static boolean esDefinitivo(FeignException e) {
        return e.status() >= 400 && e.status() < 500 && e.status() != 409 && e.status() != 429;
    }
}
