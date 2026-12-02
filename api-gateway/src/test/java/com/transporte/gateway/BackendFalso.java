package com.transporte.gateway;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

// servidor HTTP sencillo que hace de microservicio y responde lo que recibio
class BackendFalso {

    private final HttpServer servidor;
    final AtomicReference<String> ultimoAuthorization = new AtomicReference<>();
    final AtomicReference<String> ultimaRuta = new AtomicReference<>();

    BackendFalso() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            ultimoAuthorization.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            ultimaRuta.set(intercambio.getRequestURI().toString());
            byte[] cuerpo = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(200, cuerpo.length);
            try (OutputStream salida = intercambio.getResponseBody()) {
                salida.write(cuerpo);
            }
        });
        servidor.start();
    }

    String url() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    void detener() {
        servidor.stop(0);
    }
}
