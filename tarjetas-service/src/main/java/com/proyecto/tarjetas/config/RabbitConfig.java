package com.proyecto.tarjetas.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "transporte.eventos";

    public static final String RK_SALDO_ACTUALIZADO = "saldo.actualizado";
    public static final String RK_BENEFICIO_APROBADO = "beneficio.aprobado";
    public static final String RK_BENEFICIO_VENCIDO = "beneficio.vencido";
    public static final String RK_USUARIO_DESACTIVADO = "usuario.desactivado";

    public static final String Q_BENEFICIO_APROBADO = "tarjetas.beneficio-aprobado";
    public static final String Q_BENEFICIO_VENCIDO = "tarjetas.beneficio-vencido";
    public static final String Q_USUARIO_DESACTIVADO = "tarjetas.usuario-desactivado";

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue beneficioAprobadoQueue() {
        return new Queue(Q_BENEFICIO_APROBADO, true);
    }

    @Bean
    public Queue beneficioVencidoQueue() {
        return new Queue(Q_BENEFICIO_VENCIDO, true);
    }

    @Bean
    public Binding beneficioAprobadoBinding(Queue beneficioAprobadoQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(beneficioAprobadoQueue).to(eventsExchange).with(RK_BENEFICIO_APROBADO);
    }

    @Bean
    public Binding beneficioVencidoBinding(Queue beneficioVencidoQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(beneficioVencidoQueue).to(eventsExchange).with(RK_BENEFICIO_VENCIDO);
    }

    @Bean
    public Queue usuarioDesactivadoQueue() {
        return new Queue(Q_USUARIO_DESACTIVADO, true);
    }

    @Bean
    public Binding usuarioDesactivadoBinding(Queue usuarioDesactivadoQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(usuarioDesactivadoQueue).to(eventsExchange).with(RK_USUARIO_DESACTIVADO);
    }

    /** Serializador de los eventos: JSON con el ObjectMapper de Spring (fechas en ISO-8601). */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
