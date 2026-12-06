package com.transporte.transacciones.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "transporte.eventos";
    public static final String RK_SALDO_ACTUALIZADO = "saldo.actualizado";

    public static final String COLA_SALDO_ACTUALIZADO = "transacciones.saldo-actualizado";
    public static final String COLA_SALDO_ACTUALIZADO_DLQ = "transacciones.saldo-actualizado.dlq";

    @Bean
    public TopicExchange exchangeEventos() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue colaSaldoActualizado() {
        return QueueBuilder.durable(COLA_SALDO_ACTUALIZADO)
                .deadLetterExchange("")
                .deadLetterRoutingKey(COLA_SALDO_ACTUALIZADO_DLQ)
                .build();
    }

    @Bean
    public Queue colaSaldoActualizadoDlq() {
        return QueueBuilder.durable(COLA_SALDO_ACTUALIZADO_DLQ).build();
    }

    @Bean
    public Binding bindingSaldoActualizado(Queue colaSaldoActualizado, TopicExchange exchangeEventos) {
        return BindingBuilder.bind(colaSaldoActualizado).to(exchangeEventos).with(RK_SALDO_ACTUALIZADO);
    }
}
