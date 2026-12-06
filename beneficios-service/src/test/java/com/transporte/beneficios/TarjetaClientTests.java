package com.transporte.beneficios;

import com.transporte.beneficios.client.TarjetaClient;
import com.transporte.beneficios.client.TarjetaInfo;
import com.transporte.beneficios.client.TarjetasApi;
import com.transporte.beneficios.exception.ApiException;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TarjetaClientTests {

    private final TarjetasApi api = mock(TarjetasApi.class);
    private final TarjetaClient cliente = new TarjetaClient(api);

    @Test
    void leeLaTarjetaYReenviaElToken() {
        UUID dueno = UUID.randomUUID();
        when(api.obtener(42L, "Bearer token-del-usuario")).thenReturn(new TarjetaInfo(42L, dueno, "ACTIVA"));

        TarjetaInfo tarjeta = cliente.obtener(42L, "token-del-usuario");

        assertThat(tarjeta.idUsuario()).isEqualTo(dueno);
        assertThat(tarjeta.estado()).isEqualTo("ACTIVA");
    }

    @Test
    void aceptaElNombreDeCampoQueUsaTarjetas() {
        UUID dueno = UUID.randomUUID();
        ObjectMapper mapper = JsonMapper.builder().build();

        TarjetaInfo tarjeta = mapper.readValue("{\"idTarjeta\": 42, \"usuarioId\": \"" + dueno
                + "\", \"estado\": \"ACTIVA\", \"saldo\": 4.15}", TarjetaInfo.class);

        assertThat(tarjeta.idUsuario()).isEqualTo(dueno);
    }

    @Test
    void convierteLosErroresAlFormatoDelContrato() {
        when(api.obtener(eq(1L), anyString())).thenThrow(error(404));
        when(api.obtener(eq(2L), anyString())).thenThrow(error(403));
        when(api.obtener(eq(3L), anyString())).thenThrow(error(500));

        assertThatThrownBy(() -> cliente.obtener(1L, "t"))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCodigo()).isEqualTo("TARJETA_NO_ENCONTRADA"));
        assertThatThrownBy(() -> cliente.obtener(2L, "t"))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCodigo()).isEqualTo("TARJETA_AJENA"));
        assertThatThrownBy(() -> cliente.obtener(3L, "t"))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    private FeignException error(int status) {
        Request request = Request.create(Request.HttpMethod.GET, "/api/tarjetas/1", Map.of(), null,
                StandardCharsets.UTF_8, null);
        Response response = Response.builder().status(status).reason("error").request(request).headers(Map.of())
                .build();
        return FeignException.errorStatus("obtener", response);
    }
}
