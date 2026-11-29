package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.tarjetas.config.RabbitConfig;
import com.proyecto.tarjetas.dto.UsoRequest;
import com.proyecto.tarjetas.entity.Tarjeta;
import com.proyecto.tarjetas.repository.TarjetaRepository;
import com.proyecto.tarjetas.service.TarjetaService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EventosTest {

    private static final UUID ANA = UUID.randomUUID();

    private final ObjectMapper mapper = Jackson2ObjectMapperBuilder.json().build();
    private final TarjetaRepository repository = mock(TarjetaRepository.class);
    private final ApplicationEventPublisher eventos = mock(ApplicationEventPublisher.class);
    private final TarjetaService service = new TarjetaService(repository, eventos);
    private final BeneficioEventListener beneficios = new BeneficioEventListener(service, new EventoReader(mapper));
    private final UsuarioEventListener usuarios = new UsuarioEventListener(service, new EventoReader(mapper));

    @Test
    void saldoActualizadoSalePorElExchangeAcordadoConSobreYDatosDelPasaje() throws Exception {
        Tarjeta tarjeta = tarjeta(42L, "5.00", "30.00");
        when(repository.findByNumeroTarjeta("100")).thenReturn(Optional.of(tarjeta));
        UsoRequest uso = new UsoRequest();
        uso.setMonto(new BigDecimal("0.85"));
        uso.setSistema("METRO");
        uso.setEstacionRuta("Albrook");
        service.registrarUso("100", uso);
        ArgumentCaptor<Object> datos = ArgumentCaptor.forClass(Object.class);
        verify(eventos).publishEvent(datos.capture());

        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        new SaldoEventPublisher(rabbit).publicar((SaldoActualizadoDatos) datos.getValue());
        ArgumentCaptor<Object> sobre = ArgumentCaptor.forClass(Object.class);
        verify(rabbit).convertAndSend(eq("transporte.eventos"), eq("saldo.actualizado"), sobre.capture());

        Message mensaje = new RabbitConfig().jsonMessageConverter(mapper)
                .toMessage(sobre.getValue(), new MessageProperties());
        JsonNode json = mapper.readTree(mensaje.getBody());
        assertEquals(List.of("eventId", "tipo", "version", "ocurridoEn", "datos"), campos(json));
        assertEquals("SaldoActualizado", json.get("tipo").asText());
        assertTrue(json.get("ocurridoEn").asText().matches("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\dZ"));
        JsonNode d = json.get("datos");
        assertEquals(List.of("idOperacion", "idTarjeta", "idUsuario", "tipo", "naturaleza", "monto",
                "saldoAnterior", "saldoResultante", "idReferencia", "pasaje"), campos(d));
        assertEquals(List.of("sistema", "estacionRuta", "tarifaBase", "descuentoAplicado", "montoCobrado"),
                campos(d.get("pasaje")));
        assertEquals("PASAJE", d.get("tipo").asText());
        assertEquals("DEBITO", d.get("naturaleza").asText());
        assertEquals(0.59, d.get("monto").asDouble());
        assertEquals(4.41, d.get("saldoResultante").asDouble());
    }

    @Test
    void losBeneficiosAfectanSoloALaTarjetaIndicada() {
        Tarjeta tarjeta = tarjeta(42L, "5.00", "0.00");
        when(repository.findByIdTarjeta(42L)).thenReturn(Optional.of(tarjeta));

        beneficios.onBeneficioAprobado(evento("BeneficioAprobado",
                "{\"idTarjeta\":42,\"idUsuario\":\"" + ANA + "\",\"porcentajeDescuento\":30.00}"));
        assertEquals(new BigDecimal("30.00"), tarjeta.getPorcentajeDescuento());

        beneficios.onBeneficioVencido(evento("BeneficioVencido", "{\"idTarjeta\":42,\"motivo\":\"VENCIDO\"}"));
        assertEquals(new BigDecimal("0.00"), tarjeta.getPorcentajeDescuento());
        verify(repository, never()).findByUsuarioId(any());
    }

    @Test
    void usuarioDesactivadoBloqueaSusTarjetas() {
        Tarjeta una = tarjeta(1L, "1.00", "0.00");
        Tarjeta otra = tarjeta(2L, "2.00", "0.00");
        when(repository.findByUsuarioId(ANA)).thenReturn(List.of(una, otra));

        usuarios.onUsuarioDesactivado(evento("UsuarioDesactivado",
                "{\"idUsuario\":\"" + ANA + "\",\"desactivadoEn\":\"2026-11-15T12:30:00Z\"}"));

        assertEquals("BLOQUEADA", una.getEstado());
        assertEquals("BLOQUEADA", otra.getEstado());
        verify(repository).saveAll(List.of(una, otra));
    }

    @Test
    void losEventosInvalidosSeDescartanSinReintento() {
        for (Message malo : List.of(
                mensaje("no es json"),
                mensaje("{\"usuarioId\":\"" + ANA + "\",\"porcentajeDescuento\":30}"),
                evento("BeneficioAprobado", "{\"porcentajeDescuento\":30}"),
                evento("BeneficioAprobado", "{\"idTarjeta\":99,\"porcentajeDescuento\":30}"))) {
            assertThrows(AmqpRejectAndDontRequeueException.class, () -> beneficios.onBeneficioAprobado(malo));
        }
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> usuarios.onUsuarioDesactivado(evento("UsuarioDesactivado", "{}")));
        verify(repository, never()).saveAll(any());
    }

    private static Tarjeta tarjeta(Long idTarjeta, String saldo, String descuento) {
        return Tarjeta.builder().id(UUID.randomUUID()).idTarjeta(idTarjeta).numeroTarjeta("100").usuarioId(ANA)
                .saldo(new BigDecimal(saldo)).estado("ACTIVA")
                .porcentajeDescuento(new BigDecimal(descuento)).build();
    }

    private static Message evento(String tipo, String datos) {
        return mensaje("{\"eventId\":\"" + UUID.randomUUID() + "\",\"tipo\":\"" + tipo
                + "\",\"version\":1,\"ocurridoEn\":\"2026-11-15T12:30:00Z\",\"datos\":" + datos + "}");
    }

    private static Message mensaje(String cuerpo) {
        return new Message(cuerpo.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    private static List<String> campos(JsonNode nodo) {
        List<String> nombres = new ArrayList<>();
        nodo.fieldNames().forEachRemaining(nombres::add);
        return nombres;
    }
}
