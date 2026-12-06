package com.transporte.transacciones.messaging;

import com.transporte.transacciones.config.RabbitConfig;
import com.transporte.transacciones.service.TransaccionService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

@Component
public class SaldoActualizadoListener {

    private final TransaccionService transaccionService;
    private final ObjectMapper objectMapper;

    public SaldoActualizadoListener(TransaccionService transaccionService, ObjectMapper objectMapper) {
        this.transaccionService = transaccionService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.COLA_SALDO_ACTUALIZADO)
    public void recibir(Message mensaje) {
        SaldoActualizadoDatos datos;
        Instant ocurridoEn;
        try {
            JsonNode evento = objectMapper.readTree(mensaje.getBody());
            datos = objectMapper.treeToValue(evento.path("datos"), SaldoActualizadoDatos.class);
            ocurridoEn = objectMapper.treeToValue(evento.path("ocurridoEn"), Instant.class);
        } catch (JacksonException ex) {
            throw new AmqpRejectAndDontRequeueException("Evento SaldoActualizado con formato invalido", ex);
        }
        if (datos == null || ocurridoEn == null || datos.idOperacion() == null || datos.idTarjeta() == null
                || datos.tipo() == null || datos.naturaleza() == null || datos.monto() == null
                || datos.saldoResultante() == null || datos.idReferencia() == null) {
            throw new AmqpRejectAndDontRequeueException("Evento SaldoActualizado incompleto");
        }
        if ("PASAJE".equals(datos.tipo()) && datos.pasaje() == null) {
            throw new AmqpRejectAndDontRequeueException("Evento SaldoActualizado de pasaje sin detalle");
        }
        transaccionService.registrar(datos, ocurridoEn);
    }
}
