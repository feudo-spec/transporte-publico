package com.proyecto.tarjetas.client;

import com.proyecto.tarjetas.exception.ServicioNoDisponibleException;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FamiliaClientTest {

    private final FamiliaApi api = mock(FamiliaApi.class);
    private final FamiliaClient client = new FamiliaClient(api);

    @Test
    void consultaLaTitularidadReenviandoElToken() {
        UUID titular = UUID.randomUUID();
        UUID hijo = UUID.randomUUID();
        when(api.titularidad(titular, "Bearer token-123"))
                .thenReturn(new TitularidadResponse(titular, true, 3L, List.of(hijo)));

        TitularidadResponse respuesta = client.titularidad(titular, "token-123");

        assertTrue(respuesta.esTitularDe(hijo));
        assertFalse(respuesta.esTitularDe(UUID.randomUUID()));
    }

    @Test
    void siFamiliaFallaLanza503() {
        Request request = Request.create(Request.HttpMethod.GET, "/internal/familia/titular/x", Map.of(), null,
                StandardCharsets.UTF_8, null);
        Response response = Response.builder().status(500).reason("error").request(request).headers(Map.of()).build();
        when(api.titularidad(any(), anyString())).thenThrow(FeignException.errorStatus("titularidad", response));

        assertThrows(ServicioNoDisponibleException.class, () -> client.titularidad(UUID.randomUUID(), "t"));
    }
}
