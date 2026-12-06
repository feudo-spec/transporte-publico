package com.transporte.gateway.limite;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

// ventana fija de un minuto, guardada en memoria (sirve para una sola instancia de la Gateway)
@Component
public class LimitadorPeticiones {

    private static final long VENTANA_MS = 60_000;

    private final ConcurrentHashMap<String, Ventana> ventanas = new ConcurrentHashMap<>();
    private final Clock reloj;

    public LimitadorPeticiones() {
        this(Clock.systemUTC());
    }

    LimitadorPeticiones(Clock reloj) {
        this.reloj = reloj;
    }

    public Resultado intentar(String clave, int limite) {
        long ahora = reloj.millis();
        long inicio = ahora - (ahora % VENTANA_MS);
        Ventana ventana = ventanas.compute(clave, (k, actual) ->
                actual == null || actual.inicio != inicio ? new Ventana(inicio) : actual);
        int usadas = ventana.contador.incrementAndGet();
        if (usadas <= limite) {
            return new Resultado(true, 0);
        }
        long segundos = Math.max(1, (inicio + VENTANA_MS - ahora + 999) / 1000);
        return new Resultado(false, segundos);
    }

    @Scheduled(fixedDelay = 60_000)
    public void quitarVencidas() {
        long ahora = reloj.millis();
        ventanas.values().removeIf(v -> v.inicio + VENTANA_MS <= ahora);
    }

    public void limpiar() {
        ventanas.clear();
    }

    public record Resultado(boolean permitido, long reintentarEnSegundos) {
    }

    private static final class Ventana {
        private final long inicio;
        private final AtomicInteger contador = new AtomicInteger();

        private Ventana(long inicio) {
            this.inicio = inicio;
        }
    }
}
