package com.proyecto.tarjetas.event;

import com.proyecto.tarjetas.config.RabbitConfig;
import com.proyecto.tarjetas.service.TarjetaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BeneficioEventListener {

    private final TarjetaService service;

    @RabbitListener(queues = RabbitConfig.Q_BENEFICIO_APROBADO)
    public void onBeneficioAprobado(BeneficioAprobadoEvent event) {
        log.info("BeneficioAprobado recibido: {}", event);
        service.aplicarDescuento(event.usuarioId(), event.porcentajeDescuento());
    }

    @RabbitListener(queues = RabbitConfig.Q_BENEFICIO_VENCIDO)
    public void onBeneficioVencido(BeneficioVencidoEvent event) {
        log.info("BeneficioVencido recibido: {}", event);
        service.quitarDescuento(event.usuarioId());
    }
}
