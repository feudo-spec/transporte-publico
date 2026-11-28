package com.transporte.beneficios;

import com.transporte.beneficios.client.TarjetaClient;
import com.transporte.beneficios.client.TarjetaInfo;
import com.transporte.beneficios.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TarjetaClientTests {

    private MockRestServiceServer servidor;
    private TarjetaClient cliente;

    @BeforeEach
    void preparar() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://tarjetas");
        servidor = MockRestServiceServer.bindTo(builder).build();
        cliente = new TarjetaClient(builder.build());
    }

    @Test
    void leeLaTarjetaYReenviaElToken() {
        UUID dueno = UUID.randomUUID();
        servidor.expect(requestTo("http://tarjetas/api/tarjetas/42"))
                .andExpect(header("Authorization", "Bearer token-del-usuario"))
                .andRespond(withSuccess("{\"idTarjeta\": 42, \"idUsuario\": \"" + dueno + "\", \"estado\": \"ACTIVA\"}",
                        MediaType.APPLICATION_JSON));

        TarjetaInfo tarjeta = cliente.obtener(42L, "token-del-usuario");

        assertThat(tarjeta.idUsuario()).isEqualTo(dueno);
        assertThat(tarjeta.estado()).isEqualTo("ACTIVA");
    }

    @Test
    void aceptaLosNombresDeCampoDeCarlos() {
        UUID dueno = UUID.randomUUID();
        servidor.expect(requestTo("http://tarjetas/api/tarjetas/42"))
                .andRespond(withSuccess("{\"id\": 42, \"usuarioId\": \"" + dueno + "\", \"estado\": \"ACTIVA\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(cliente.obtener(42L, "t").idUsuario()).isEqualTo(dueno);
    }

    @Test
    void convierteLosErroresAlFormatoDelContrato() {
        servidor.expect(requestTo("http://tarjetas/api/tarjetas/1")).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> cliente.obtener(1L, "t"))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCodigo()).isEqualTo("TARJETA_NO_ENCONTRADA"));

        servidor.reset();
        servidor.expect(requestTo("http://tarjetas/api/tarjetas/2")).andRespond(withServerError());
        assertThatThrownBy(() -> cliente.obtener(2L, "t"))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
