package com.proyecto.tarjetas.client;

import com.proyecto.tarjetas.exception.ServicioNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FamiliaClientTest {

    private HttpServer servidor;

    @AfterEach
    void detener() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void consultaLaTitularidadReenviandoElToken() throws IOException {
        UUID titular = UUID.randomUUID();
        UUID hijo = UUID.randomUUID();
        AtomicReference<String> llamada = new AtomicReference<>();
        String url = iniciar(200, "{\"usuarioId\":\"" + titular + "\",\"esTitular\":true,\"familiaId\":3,"
                + "\"dependientes\":[\"" + hijo + "\"]}", llamada);

        TitularidadResponse respuesta = new FamiliaClient(url).titularidad(titular, "token-123");

        assertEquals("GET /internal/familia/titular/" + titular + " Bearer token-123", llamada.get());
        assertTrue(respuesta.esTitularDe(hijo));
        assertEquals(List.of(hijo), respuesta.dependientes());
        assertFalse(respuesta.esTitularDe(UUID.randomUUID()));
    }

    @Test
    void siFamiliaFallaLanza503() throws IOException {
        String url = iniciar(500, "{}", new AtomicReference<>());

        assertThrows(ServicioNoDisponibleException.class,
                () -> new FamiliaClient(url).titularidad(UUID.randomUUID(), "t"));
        assertThrows(ServicioNoDisponibleException.class,
                () -> new FamiliaClient("http://localhost:1").titularidad(UUID.randomUUID(), "t"));
    }

    private String iniciar(int estado, String cuerpo, AtomicReference<String> llamada) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/", intercambio -> {
            llamada.set(intercambio.getRequestMethod() + " " + intercambio.getRequestURI().getPath() + " "
                    + intercambio.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
        return "http://localhost:" + servidor.getAddress().getPort();
    }
}
