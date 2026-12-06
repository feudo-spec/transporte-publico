package com.proyecto.tarjetas.event;

import com.proyecto.tarjetas.config.RabbitConfig;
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
public class UsuarioEventListener {

    private final TarjetaService service;
    private final EventoReader reader;

    @RabbitListener(queues = RabbitConfig.Q_USUARIO_DESACTIVADO)
    public void onUsuarioDesactivado(Message mensaje) {
        var evento = reader.leer(mensaje, UsuarioDesactivadoDatos.class);
        if (evento.datos().idUsuario() == null) {
            throw new AmqpRejectAndDontRequeueException("UsuarioDesactivado sin datos.idUsuario");
        }
        log.info("UsuarioDesactivado recibido (eventId={}): {}", evento.eventId(), evento.datos());
        service.bloquearPorUsuario(evento.datos().idUsuario());
    }
}
