package com.proyecto.tarjetas.event;

import com.proyecto.tarjetas.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Publica en RabbitMQ solo después de que la transacción de BD hizo commit. */
@Slf4j
@Component
@RequiredArgsConstructor
public class SaldoEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publicar(SaldoActualizadoDatos datos) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RK_SALDO_ACTUALIZADO,
                    EventEnvelope.nuevo("SaldoActualizado", datos));
        } catch (Exception e) {
            
            log.error("No se pudo publicar SaldoActualizado de tarjeta {}", datos.idTarjeta(), e);
        }
    }
}
