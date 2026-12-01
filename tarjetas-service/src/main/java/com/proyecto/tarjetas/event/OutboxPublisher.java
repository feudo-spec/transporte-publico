package com.proyecto.tarjetas.event;

import com.proyecto.tarjetas.config.RabbitConfig;
import com.proyecto.tarjetas.entity.OutboxEvento;
import com.proyecto.tarjetas.repository.OutboxEventoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventoRepository repository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelayString = "${outbox.intervalo-ms}")
    @Transactional
    public int publicarPendientes() {
        int publicados = 0;
        for (OutboxEvento evento : repository.findTop50ByPublicadoEnIsNullOrderByCreadoEn()) {
            try {
                rabbitTemplate.send(RabbitConfig.EXCHANGE, evento.getRoutingKey(), mensaje(evento));
            } catch (RuntimeException e) {
                log.warn("No se pudo publicar el evento {}; se reintenta despues", evento.getIdEvento(), e);
                break;
            }
            evento.marcarPublicado();
            publicados++;
        }
        return publicados;
    }

    private Message mensaje(OutboxEvento evento) {
        return MessageBuilder.withBody(evento.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(evento.getIdEvento().toString())
                .build();
    }
}
