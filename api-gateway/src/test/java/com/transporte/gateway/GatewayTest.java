package com.transporte.gateway;

import com.transporte.gateway.limite.LimitadorPeticiones;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "jwt.secret=" + Tokens.SECRETO,
        "gateway.limite.por-minuto=5",
        "gateway.limite.autenticacion-por-minuto=3"
})
@AutoConfigureWebTestClient
class GatewayTest {

    private static final BackendFalso backend = crearBackend();

    @Autowired
    WebTestClient cliente;

    @Autowired
    LimitadorPeticiones limitador;

    @DynamicPropertySource
    static void rutas(DynamicPropertyRegistry registro) {
        registro.add("AUTH_SERVICE_URL", backend::url);
        registro.add("TARJETAS_SERVICE_URL", backend::url);
        registro.add("FAMILIA_SERVICE_URL", backend::url);
        // nadie escucha en ese puerto, simula un servicio caido
        registro.add("RECARGAS_SERVICE_URL", () -> "http://127.0.0.1:" + puertoLibre());
    }

    @AfterAll
    static void detener() {
        backend.detener();
    }

    @BeforeEach
    void reiniciar() {
        limitador.limpiar();
        backend.ultimoAuthorization.set(null);
        backend.ultimaRuta.set(null);
    }

    @Test
    void loginEsPublico() {
        cliente.post().uri("/api/auth/login").exchange()
                .expectStatus().isOk();
        assertThat(backend.ultimaRuta.get()).isEqualTo("/api/auth/login");
    }

    @Test
    void sinTokenDevuelve401() {
        cliente.get().uri("/api/tarjetas").exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.codigo").isEqualTo("NO_AUTENTICADO")
                .jsonPath("$.ruta").isEqualTo("/api/tarjetas");
        assertThat(backend.ultimaRuta.get()).isNull();
    }

    @Test
    void tokenInvalidoDevuelve401() {
        for (String token : new String[]{Tokens.vencido("1"), Tokens.otroEmisor("1"), Tokens.otraFirma("1"), "basura"}) {
            cliente.get().uri("/api/tarjetas")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectBody().jsonPath("$.codigo").isEqualTo("NO_AUTENTICADO");
        }
        assertThat(backend.ultimaRuta.get()).isNull();
    }

    @Test
    void tokenValidoSeReenviaAlServicio() {
        String token = Tokens.valido("7");
        cliente.get().uri("/api/tarjetas/5?x=1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.ok").isEqualTo(true);
        assertThat(backend.ultimoAuthorization.get()).isEqualTo("Bearer " + token);
        assertThat(backend.ultimaRuta.get()).isEqualTo("/api/tarjetas/5?x=1");
    }

    @Test
    void rutasInternasNoSeExponen() {
        cliente.get().uri("/internal/tarjetas/1").exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.codigo").isEqualTo("NO_ENCONTRADO");
        assertThat(backend.ultimaRuta.get()).isNull();
    }

    @Test
    void rutaDesconocidaDevuelve404() {
        cliente.get().uri("/api/otra-cosa")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + Tokens.valido("1"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.codigo").isEqualTo("NO_ENCONTRADO");
    }

    @Test
    void servicioCaidoDevuelve503() {
        cliente.get().uri("/api/recargas")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + Tokens.valido("1"))
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.codigo").isEqualTo("SERVICIO_NO_DISPONIBLE");
    }

    @Test
    void limitePorUsuario() {
        String token = Tokens.valido("9");
        for (int i = 0; i < 5; i++) {
            cliente.get().uri("/api/familias")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .exchange().expectStatus().isOk();
        }
        cliente.get().uri("/api/familias")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isEqualTo(429)
                .expectHeader().exists("Retry-After")
                .expectBody().jsonPath("$.codigo").isEqualTo("LIMITE_EXCEDIDO");

        // otro usuario tiene su propio contador
        cliente.get().uri("/api/familias")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + Tokens.valido("10"))
                .exchange().expectStatus().isOk();
    }

    @Test
    void limiteDeLoginPorIp() {
        for (int i = 0; i < 3; i++) {
            cliente.post().uri("/api/auth/login").header("X-Forwarded-For", "10.0.0.1")
                    .exchange().expectStatus().isOk();
        }
        cliente.post().uri("/api/auth/login").header("X-Forwarded-For", "10.0.0.1")
                .exchange().expectStatus().isEqualTo(429);
        cliente.post().uri("/api/auth/login").header("X-Forwarded-For", "10.0.0.2")
                .exchange().expectStatus().isOk();
    }

    @Test
    void corsPermiteElFront() {
        cliente.options().uri("/api/tarjetas")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");
    }

    @Test
    void corsRechazaOtroOrigen() {
        cliente.options().uri("/api/tarjetas")
                .header(HttpHeaders.ORIGIN, "http://pagina-mala.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void healthEsPublico() {
        cliente.get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP");
    }

    private static BackendFalso crearBackend() {
        try {
            return new BackendFalso();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int puertoLibre() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
