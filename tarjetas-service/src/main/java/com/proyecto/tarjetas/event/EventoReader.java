package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.stereotype.Component;

import java.io.IOException;


@Component
@RequiredArgsConstructor
public class EventoReader {

    private final ObjectMapper objectMapper;

    public <T> EventEnvelope<T> leer(Message mensaje, Class<T> tipoDatos) {
        JavaType tipo = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, tipoDatos);
        EventEnvelope<T> evento;
        try {
            evento = objectMapper.readValue(mensaje.getBody(), tipo);
        } catch (IOException e) {
            throw new AmqpRejectAndDontRequeueException("Evento con formato inválido", e);
        }
        if (evento == null || evento.eventId() == null || evento.datos() == null
                || evento.version() != EventEnvelope.VERSION) {
            throw new AmqpRejectAndDontRequeueException(
                    "Evento sin sobre común válido (eventId, version 1 y datos)");
        }
        return evento;
    }
}
