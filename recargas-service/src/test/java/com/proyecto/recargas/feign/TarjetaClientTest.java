package com.proyecto.recargas.feign;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Comprueba, con la configuración real de application.yml, la ruta y la clave que se envían. */
@SpringBootTest(classes = TarjetaClientTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "internal.api-key=clave-interna-de-pruebas")
class TarjetaClientTest {

    @SpringBootConfiguration
    @EnableFeignClients(clients = TarjetaClient.class)
    @ImportAutoConfiguration({FeignAutoConfiguration.class, JacksonAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class})
    static class Config {
    }

    private static final AtomicReference<String> RUTA = new AtomicReference<>();
    private static final AtomicReference<String> CLAVE = new AtomicReference<>();
    private static final HttpServer SERVIDOR = iniciar();

    @Autowired
    private TarjetaClient client;

    @DynamicPropertySource
    static void url(DynamicPropertyRegistry registry) {
        registry.add("tarjetas-service.url", () -> "http://localhost:" + SERVIDOR.getAddress().getPort());
    }

    @AfterAll
    static void detener() {
        SERVIDOR.stop(0);
    }

    @Test
    void llamaALaRutaInternaConLaClave() {
        client.acreditar(new AcreditarRequest(UUID.randomUUID(), new BigDecimal("5.00"), "REC-1"));

        assertEquals("/internal/tarjetas/acreditar", RUTA.get());
        assertEquals("clave-interna-de-pruebas", CLAVE.get());
    }

    private static HttpServer iniciar() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/", intercambio -> {
                RUTA.set(intercambio.getRequestURI().getPath());
                CLAVE.set(intercambio.getRequestHeaders().getFirst("X-Internal-Key"));
                byte[] cuerpo = "{}".getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().add("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
                intercambio.close();
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
