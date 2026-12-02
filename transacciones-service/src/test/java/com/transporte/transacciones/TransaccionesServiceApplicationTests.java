package com.transporte.transacciones;

import com.transporte.transacciones.client.TarjetaInfo;
import com.transporte.transacciones.client.TarjetasClient;
import com.transporte.transacciones.messaging.SaldoActualizadoListener;
import com.transporte.transacciones.repository.PagoPasajeRepository;
import com.transporte.transacciones.repository.TransaccionRepository;
import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TransaccionesServiceApplicationTests {

    private static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";
    private static final long TARJETA = 42L;

    private final NimbusJwtEncoder encoder = NimbusJwtEncoder
            .withSecretKey(new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256")).build();

    private final UUID ana = UUID.randomUUID();
    private final UUID beto = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SaldoActualizadoListener listener;

    @Autowired
    private TransaccionRepository transaccionRepository;

    @Autowired
    private PagoPasajeRepository pagoRepository;

    @MockitoBean
    private TarjetasClient tarjetasClient;

    @BeforeEach
    void limpiar() {
        pagoRepository.deleteAllInBatch();
        transaccionRepository.deleteAllInBatch();
        reset(tarjetasClient);
        dueno(TARJETA, ana);
    }

    @Test
    void registraUnaRecargaYNoLaDuplicaSiElEventoLlegaDosVeces() {
        UUID operacion = UUID.randomUUID();
        Message evento = recarga(operacion, TARJETA, ana, "5.00", "5.00", "REC-1", "2026-11-20T15:00:00Z");

        listener.recibir(evento);
        listener.recibir(evento);

        assertThat(transaccionRepository.count()).isEqualTo(1);
        var guardada = transaccionRepository.findAll().getFirst();
        assertThat(guardada.getIdOperacion()).isEqualTo(operacion);
        assertThat(guardada.getTipo()).isEqualTo("RECARGA");
        assertThat(guardada.getNaturaleza()).isEqualTo("CREDITO");
        assertThat(guardada.getFechaHora()).isEqualTo(Instant.parse("2026-11-20T15:00:00Z"));
    }

    @Test
    void unPasajeGuardaElDetalleEnPagoPasaje() throws Exception {
        listener.recibir(pasaje(UUID.randomUUID(), TARJETA, ana, "METRO", "Albrook", "4.41",
                "2026-11-20T16:00:00Z"));

        assertThat(pagoRepository.count()).isEqualTo(1);
        pedir("/api/transacciones?tarjeta=42", ana, "USUARIO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].tipo").value("PASAJE"))
                .andExpect(jsonPath("$.contenido[0].naturaleza").value("DEBITO"))
                .andExpect(jsonPath("$.contenido[0].pasaje.sistema").value("METRO"))
                .andExpect(jsonPath("$.contenido[0].pasaje.tarifaBase").value(0.85))
                .andExpect(jsonPath("$.contenido[0].pasaje.montoCobrado").value(0.59));
    }

    @Test
    void unEventoIncompletoVaALaDlq() {
        Message sinTarjeta = mensaje("""
                {"eventId":"%s","tipo":"SaldoActualizado","version":1,"ocurridoEn":"2026-11-20T15:00:00Z",
                 "datos":{"idOperacion":"%s","tipo":"RECARGA"}}
                """.formatted(UUID.randomUUID(), UUID.randomUUID()));
        assertThatThrownBy(() -> listener.recibir(sinTarjeta)).isInstanceOf(AmqpRejectAndDontRequeueException.class);

        assertThatThrownBy(() -> listener.recibir(mensaje("no es json")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThat(transaccionRepository.count()).isZero();
    }

    @Test
    void elDuenoVeLoAnonimoDeAntesDeVincularlaPeroNoLoDelDuenoAnterior() throws Exception {
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, null, "1.00", "1.00", "ANON-1", "2026-11-01T12:00:00Z"));
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, beto, "2.00", "3.00", "BETO-1", "2026-11-05T12:00:00Z"));
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, null, "3.00", "6.00", "ANON-2", "2026-11-10T12:00:00Z"));
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, ana, "4.00", "10.00", "ANA-1", "2026-11-15T12:00:00Z"));

        pedir("/api/transacciones?tarjeta=42", ana, "USUARIO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.contenido[*].idReferencia", contains("ANA-1", "ANON-2")));

        pedir("/api/transacciones?tarjeta=42", UUID.randomUUID(), "ADMINISTRADOR")
                .andExpect(jsonPath("$.totalElementos").value(4));
    }

    @Test
    void laReglaFuncionaAunqueLosEventosTenganLaMismaHora() throws Exception {
        String mismaHora = "2026-11-15T12:00:00Z";
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, beto, "2.00", "2.00", "BETO-1", mismaHora));
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, null, "3.00", "5.00", "ANON-1", mismaHora));

        pedir("/api/transacciones?tarjeta=42", ana, "USUARIO")
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].idReferencia").value("ANON-1"));
    }

    @Test
    void elTitularVeLoQueVeSuDependiente() throws Exception {
        UUID titular = UUID.randomUUID();
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, ana, "4.00", "4.00", "ANA-1", "2026-11-15T12:00:00Z"));

        pedir("/api/transacciones?tarjeta=42", titular, "USUARIO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].idReferencia").value("ANA-1"));
        verify(tarjetasClient).obtener(eq(TARJETA), startsWith("Bearer "));
    }

    @Test
    void filtraPorTipoFechasYSistema() throws Exception {
        listener.recibir(recarga(UUID.randomUUID(), TARJETA, ana, "5.00", "5.00", "REC-1", "2026-11-01T12:00:00Z"));
        listener.recibir(pasaje(UUID.randomUUID(), TARJETA, ana, "METRO", "Albrook", "4.41", "2026-11-10T12:00:00Z"));
        listener.recibir(pasaje(UUID.randomUUID(), TARJETA, ana, "METROBUS", "Ruta 1", "3.82", "2026-11-20T12:00:00Z"));

        pedir("/api/transacciones?tarjeta=42&tipo=PASAJE", ana, "USUARIO")
                .andExpect(jsonPath("$.totalElementos").value(2));
        pedir("/api/transacciones?tarjeta=42&desde=2026-11-05&hasta=2026-11-15", ana, "USUARIO")
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].pasaje.sistema").value("METRO"));
        pedir("/api/transacciones/pagos?tarjeta=42&sistema=METROBUS", ana, "USUARIO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].estacionRuta").value("Ruta 1"))
                .andExpect(jsonPath("$.contenido[0].saldoResultante").value(3.82));
        pedir("/api/transacciones/pagos?tarjeta=42", ana, "USUARIO")
                .andExpect(jsonPath("$.contenido[*].sistema", contains("METROBUS", "METRO")));
    }

    @Test
    void validaLosParametros() throws Exception {
        pedir("/api/transacciones?tarjeta=42&tipo=OTRO", ana, "USUARIO")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("VALIDACION"));
        pedir("/api/transacciones?tarjeta=42&desde=2026-11-20&hasta=2026-11-01", ana, "USUARIO")
                .andExpect(status().isBadRequest());
        pedir("/api/transacciones?tarjeta=42&tamano=500", ana, "USUARIO")
                .andExpect(status().isBadRequest());
        pedir("/api/transacciones", ana, "USUARIO")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.ruta").value("/api/transacciones"));
        pedir("/api/transacciones/pagos?tarjeta=42&sistema=TREN", ana, "USUARIO")
                .andExpect(status().isBadRequest());
    }

    @Test
    void traduceLasRespuestasDeTarjetas() throws Exception {
        when(tarjetasClient.obtener(eq(1L), anyString())).thenThrow(error(403));
        when(tarjetasClient.obtener(eq(2L), anyString())).thenThrow(error(404));
        when(tarjetasClient.obtener(eq(3L), anyString())).thenThrow(error(500));

        pedir("/api/transacciones?tarjeta=1", ana, "USUARIO")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("TARJETA_AJENA"));
        pedir("/api/transacciones?tarjeta=2", ana, "USUARIO")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("TARJETA_NO_ENCONTRADA"));
        pedir("/api/transacciones/pagos?tarjeta=3", ana, "USUARIO")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
    }

    @Test
    void sinTokenOConOtroRolNoEntra() throws Exception {
        mockMvc.perform(get("/api/transacciones?tarjeta=42"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        pedir("/api/transacciones?tarjeta=42", UUID.randomUUID(), "VALIDADOR")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private void dueno(long idTarjeta, UUID usuario) {
        when(tarjetasClient.obtener(anyLong(), anyString()))
                .thenReturn(new TarjetaInfo(idTarjeta, usuario, "ACTIVA"));
    }

    private ResultActions pedir(String url, UUID usuario, String rol) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token(usuario, rol)));
    }

    private String token(UUID usuario, String rol) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("auth-service").subject(usuario.toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600)).claim("roles", List.of(rol))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private Message recarga(UUID operacion, long tarjeta, UUID usuario, String monto, String saldo, String referencia,
                            String fecha) {
        return evento(fecha, """
                {"idOperacion":"%s","idTarjeta":%d,"idUsuario":%s,"tipo":"RECARGA","naturaleza":"CREDITO",
                 "monto":%s,"saldoAnterior":0,"saldoResultante":%s,"idReferencia":"%s","pasaje":null}
                """.formatted(operacion, tarjeta, usuario == null ? "null" : "\"" + usuario + "\"", monto, saldo,
                referencia));
    }

    private Message pasaje(UUID operacion, long tarjeta, UUID usuario, String sistema, String estacion, String saldo,
                           String fecha) {
        return evento(fecha, """
                {"idOperacion":"%s","idTarjeta":%d,"idUsuario":"%s","tipo":"PASAJE","naturaleza":"DEBITO",
                 "monto":0.59,"saldoAnterior":5.00,"saldoResultante":%s,"idReferencia":"%s",
                 "pasaje":{"sistema":"%s","estacionRuta":"%s","tarifaBase":0.85,"descuentoAplicado":0.26,
                           "montoCobrado":0.59}}
                """.formatted(operacion, tarjeta, usuario, saldo, operacion, sistema, estacion));
    }

    private Message evento(String fecha, String datos) {
        return mensaje("""
                {"eventId":"%s","tipo":"SaldoActualizado","version":1,"ocurridoEn":"%s","datos":%s}
                """.formatted(UUID.randomUUID(), fecha, datos));
    }

    private Message mensaje(String json) {
        return MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8)).build();
    }

    private FeignException error(int status) {
        Request request = Request.create(Request.HttpMethod.GET, "/api/tarjetas/1", Map.of(), null,
                StandardCharsets.UTF_8, null);
        Response response = Response.builder().status(status).reason("error").request(request).headers(Map.of())
                .build();
        return FeignException.errorStatus("obtener", response);
    }
}
