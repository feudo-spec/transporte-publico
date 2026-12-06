package com.transporte.beneficios.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "transporte.eventos";

    public static final String RK_BENEFICIO_APROBADO = "beneficio.aprobado";
    public static final String RK_BENEFICIO_VENCIDO = "beneficio.vencido";

    @Bean
    public TopicExchange exchangeEventos() {
        return new TopicExchange(EXCHANGE, true, false);
    }
}
