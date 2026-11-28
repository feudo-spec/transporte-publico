package com.transporte.usuarios.config;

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

    public static final String RK_USUARIO_REGISTRADO = "usuario.registrado";
    public static final String RK_USUARIO_DESACTIVADO = "usuario.desactivado";

    public static final String COLA_USUARIO_REGISTRADO = "usuarios.usuario-registrado";
    public static final String COLA_USUARIO_REGISTRADO_DLQ = "usuarios.usuario-registrado.dlq";

    @Bean
    public TopicExchange exchangeEventos() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    // los mensajes rechazados se mandan a la DLQ en vez de perderse
    @Bean
    public Queue colaUsuarioRegistrado() {
        return QueueBuilder.durable(COLA_USUARIO_REGISTRADO)
                .deadLetterExchange("")
                .deadLetterRoutingKey(COLA_USUARIO_REGISTRADO_DLQ)
                .build();
    }

    @Bean
    public Queue colaUsuarioRegistradoDlq() {
        return QueueBuilder.durable(COLA_USUARIO_REGISTRADO_DLQ).build();
    }

    @Bean
    public Binding bindingUsuarioRegistrado(Queue colaUsuarioRegistrado, TopicExchange exchangeEventos) {
        return BindingBuilder.bind(colaUsuarioRegistrado).to(exchangeEventos).with(RK_USUARIO_REGISTRADO);
    }
}
