package com.proyecto.tarjetas.event;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;


public record EventEnvelope<T>(UUID eventId, String tipo, int version,
                               @JsonFormat(shape = JsonFormat.Shape.STRING) Instant ocurridoEn, T datos) {

    public static final int VERSION = 1;

    public static <T> EventEnvelope<T> nuevo(String tipo, T datos) {
        return new EventEnvelope<>(UUID.randomUUID(), tipo, VERSION,
                Instant.now().truncatedTo(ChronoUnit.SECONDS), datos);
    }
}
