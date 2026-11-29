package com.proyecto.tarjetas.event;

import com.proyecto.tarjetas.config.RabbitConfig;
import com.proyecto.tarjetas.exception.OperacionInvalidaException;
import com.proyecto.tarjetas.exception.TarjetaNoEncontradaException;
import com.proyecto.tarjetas.service.TarjetaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BeneficioEventListener {

    private final TarjetaService service;
    private final EventoReader reader;

    @RabbitListener(queues = RabbitConfig.Q_BENEFICIO_APROBADO)
    public void onBeneficioAprobado(Message mensaje) {
        var evento = reader.leer(mensaje, BeneficioAprobadoDatos.class);
        log.info("BeneficioAprobado recibido (eventId={}): {}", evento.eventId(), evento.datos());
        descartarSiNoAplica(() -> service.aplicarDescuento(
                evento.datos().idTarjeta(), evento.datos().porcentajeDescuento()));
    }

    @RabbitListener(queues = RabbitConfig.Q_BENEFICIO_VENCIDO)
    public void onBeneficioVencido(Message mensaje) {
        var evento = reader.leer(mensaje, BeneficioVencidoDatos.class);
        log.info("BeneficioVencido recibido (eventId={}): {}", evento.eventId(), evento.datos());
        descartarSiNoAplica(() -> service.quitarDescuento(evento.datos().idTarjeta()));
    }

    /** Reintentar datos inválidos o una tarjeta inexistente daría siempre el mismo error. */
    private void descartarSiNoAplica(Runnable accion) {
        try {
            accion.run();
        } catch (OperacionInvalidaException | TarjetaNoEncontradaException e) {
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        }
    }
}
