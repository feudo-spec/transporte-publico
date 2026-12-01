package com.proyecto.tarjetas.service;

import com.proyecto.tarjetas.config.RabbitConfig;
import com.proyecto.tarjetas.entity.OutboxEvento;
import com.proyecto.tarjetas.event.EventEnvelope;
import com.proyecto.tarjetas.event.SaldoActualizadoDatos;
import com.proyecto.tarjetas.repository.OutboxEventoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventoRepository repository;
    private final ObjectMapper objectMapper;

    /** Va dentro de la misma transaccion que el cambio de saldo: o se guardan los dos o ninguno. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarSaldoActualizado(String claveIdempotencia, SaldoActualizadoDatos datos) {
        EventEnvelope<SaldoActualizadoDatos> evento = EventEnvelope.nuevo("SaldoActualizado", datos);
        repository.saveAndFlush(new OutboxEvento(evento.eventId(), datos.idTarjeta(), evento.tipo(),
                claveIdempotencia, RabbitConfig.RK_SALDO_ACTUALIZADO, aJson(evento)));
    }

    @Transactional(readOnly = true)
    public Optional<SaldoActualizadoDatos> buscarAplicada(String claveIdempotencia) {
        return repository.findByClaveIdempotencia(claveIdempotencia).map(this::leerDatos);
    }

    private SaldoActualizadoDatos leerDatos(OutboxEvento evento) {
        JavaType tipo = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, SaldoActualizadoDatos.class);
        EventEnvelope<SaldoActualizadoDatos> sobre = objectMapper.readValue(evento.getPayload(), tipo);
        return sobre.datos();
    }

    private String aJson(Object evento) {
        return objectMapper.writeValueAsString(evento);
    }
}
