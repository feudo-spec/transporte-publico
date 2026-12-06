package com.proyecto.tarjetas;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.proyecto.tarjetas.client.FamiliaClient;
import com.proyecto.tarjetas.client.TitularidadResponse;
import com.proyecto.tarjetas.entity.Tarjeta;
import com.proyecto.tarjetas.event.OutboxPublisher;
import com.proyecto.tarjetas.exception.ServicioNoDisponibleException;
import com.proyecto.tarjetas.repository.OutboxEventoRepository;
import com.proyecto.tarjetas.repository.TarjetaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TarjetasIntegracionTest {

    private static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";
    private static final String CLAVE_INTERNA = "clave-interna-de-pruebas";

    private final UUID titular = UUID.randomUUID();
    private final UUID dependiente = UUID.randomUUID();
    private final UUID extrano = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TarjetaRepository tarjetas;

    @Autowired
    private OutboxEventoRepository outbox;

    @Autowired
    private OutboxPublisher publisher;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private FamiliaClient familiaClient;

    @BeforeEach
    void limpiar() {
        outbox.deleteAll();
        tarjetas.deleteAll();
        when(familiaClient.titularidad(any(), any()))
                .thenAnswer(i -> new TitularidadResponse(i.getArgument(0), false, null, List.of()));
        when(familiaClient.titularidad(eq(titular), any()))
                .thenReturn(new TitularidadResponse(titular, true, 1L, List.of(dependiente)));
    }

    @Test
    void unCobroRepetidoConElMismoIdOperacionNoSeCobraDosVeces() throws Exception {
        crearConSaldo("10000001", titular, "5.00");
        String uso = usoJson(UUID.randomUUID(), "0.85");

        String primera = cobrar("10000001", uso).andExpect(status().isOk())
                .andExpect(jsonPath("$.montoDebitado").value(0.85))
                .andExpect(jsonPath("$.saldoRestante").value(4.15))
                .andReturn().getResponse().getContentAsString();
        String segunda = cobrar("10000001", uso).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertEquals(objectMapper.readTree(primera), objectMapper.readTree(segunda));
        assertEquals(0, new BigDecimal("4.15").compareTo(tarjetas.findByNumeroTarjeta("10000001").orElseThrow().getSaldo()));
        assertEquals(1, outbox.count());

        cobrar("10000001", usoJson(UUID.randomUUID(), "0.85")).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoRestante").value(3.30));
        assertEquals(2, outbox.count());
    }

    @Test
    void unaRecargaRepetidaNoSeAcreditaDosVeces() throws Exception {
        Tarjeta tarjeta = crearConSaldo("10000001", titular, "0.00");
        String cuerpo = "{\"idTarjeta\": %d, \"monto\": 10, \"referencia\": \"REC-77\"}".formatted(tarjeta.getIdTarjeta());

        acreditar(cuerpo).andExpect(status().isOk()).andExpect(jsonPath("$.saldoNuevo").value(10.00));
        acreditar(cuerpo).andExpect(status().isOk()).andExpect(jsonPath("$.saldoNuevo").value(10.00));
        assertEquals(0, new BigDecimal("10.00").compareTo(tarjetas.findById(tarjeta.getIdTarjeta()).orElseThrow().getSaldo()));
        assertEquals(1, outbox.count());

        Tarjeta otra = crearConSaldo("20000002", titular, "0.00");
        acreditar("{\"idTarjeta\": %d, \"monto\": 10, \"referencia\": \"REC-77\"}".formatted(otra.getIdTarjeta()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("OPERACION_INVALIDA"));
        acreditar("{\"idTarjeta\": %d, \"monto\": 10}".formatted(tarjeta.getIdTarjeta()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void elSaldoNoPuedePasarDeCincuentaDolares() throws Exception {
        Tarjeta tarjeta = crearConSaldo("10000001", titular, "45.00");

        acreditar("{\"idTarjeta\": %d, \"monto\": 5.01, \"referencia\": \"REC-90\"}".formatted(tarjeta.getIdTarjeta()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_MAXIMO_EXCEDIDO"));
        acreditar("{\"idTarjeta\": %d, \"monto\": 5, \"referencia\": \"REC-91\"}".formatted(tarjeta.getIdTarjeta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoNuevo").value(50.00));
        assertEquals(1, outbox.count());
    }

    @Test
    void losEventosQuedanEnElOutboxYSePublicanDespues() throws Exception {
        crearConSaldo("10000001", titular, "5.00");
        cobrar("10000001", usoJson(UUID.randomUUID(), "0.85")).andExpect(status().isOk());
        assertEquals(1, outbox.findTop50ByPublicadoEnIsNullOrderByCreadoEn().size());

        assertEquals(1, publisher.publicarPendientes());

        verify(rabbitTemplate, times(1)).send(eq("transporte.eventos"), eq("saldo.actualizado"), any(Message.class));
        assertTrue(outbox.findTop50ByPublicadoEnIsNullOrderByCreadoEn().isEmpty());
        assertEquals(0, publisher.publicarPendientes());
    }

    @Test
    void losErroresSalenConElFormatoDelContrato() throws Exception {
        crearConSaldo("10000001", titular, "0.10");

        cobrar("10000001", "{\"monto\": 0.85}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.mensaje").exists())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.ruta").value("/api/tarjetas/10000001/usos"));
        cobrar("10000001", usoJson(UUID.randomUUID(), "0.85")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        cobrar("99999999", usoJson(UUID.randomUUID(), "0.85")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("TARJETA_NO_ENCONTRADA"));
        mvc.perform(get("/api/tarjetas/987654").header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("TARJETA_NO_ENCONTRADA"));
    }

    @Test
    void elTitularVeLasTarjetasDeSusDependientes() throws Exception {
        crearConSaldo("10000001", titular, "1.00");
        Tarjeta deHijo = crearConSaldo("20000002", dependiente, "7.50");
        Tarjeta ajena = crearConSaldo("30000003", extrano, "9.00");

        mvc.perform(get("/api/tarjetas/familia").header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].numeroTarjeta").value("20000002"))
                .andExpect(jsonPath("$[0].usuarioId").value(dependiente.toString()));
        mvc.perform(get("/api/tarjetas").header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(get("/api/tarjetas/" + deHijo.getIdTarjeta() + "/saldo").header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(7.50));
        mvc.perform(get("/api/tarjetas/" + ajena.getIdTarjeta()).header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mvc.perform(get("/api/tarjetas/" + deHijo.getIdTarjeta()).header("Authorization", bearer(extrano, "USUARIO")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/tarjetas/familia").header("Authorization", bearer(extrano, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void siFamiliaNoRespondeDevuelve503() throws Exception {
        Tarjeta deHijo = crearConSaldo("20000002", dependiente, "7.50");
        when(familiaClient.titularidad(eq(titular), any()))
                .thenThrow(new ServicioNoDisponibleException("No se pudo consultar la cuenta familiar"));

        mvc.perform(get("/api/tarjetas/familia").header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
        mvc.perform(get("/api/tarjetas/" + deHijo.getIdTarjeta()).header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void elAdminEmiteUnLoteYElUsuarioVinculaUnaTarjeta() throws Exception {
        String admin = bearer(UUID.randomUUID(), "ADMINISTRADOR");
        mvc.perform(post("/api/tarjetas/lotes").header("Authorization", bearer(titular, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\": 3}"))
                .andExpect(status().isForbidden());

        String cuerpo = mvc.perform(post("/api/tarjetas/lotes").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\": 3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].usuarioId").isEmpty())
                .andExpect(jsonPath("$[0].fechaVencimiento").isEmpty())
                .andReturn().getResponse().getContentAsString();
        String numero = objectMapper.readTree(cuerpo).get(0).get("numeroTarjeta").asText();
        assertTrue(numero.matches("\\d{8}"));

        vincular(numero, titular).andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(titular.toString()));
        vincular(numero, extrano).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TARJETA_YA_VINCULADA"));
        vincular("99999999", titular).andExpect(status().isNotFound());
        vincular("123", titular).andExpect(status().isBadRequest());
    }

    @Test
    void unaTarjetaAnonimaPagaYAlVincularlaConservaElSaldo() throws Exception {
        crearConSaldo("10000001", null, "5.00");
        cobrar("10000001", usoJson(UUID.randomUUID(), "0.85")).andExpect(status().isOk());

        vincular("10000001", titular).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(4.15));
    }

    @Test
    void alDesvincularVuelveASerAnonimaConSuSaldoYSinDescuento() throws Exception {
        Tarjeta tarjeta = crearConSaldo("10000001", titular, "3.00");
        tarjeta.setPorcentajeDescuento(new BigDecimal("50.00"));
        tarjetas.saveAndFlush(tarjeta);

        desvincular(tarjeta.getIdTarjeta(), extrano).andExpect(status().isForbidden());
        desvincular(tarjeta.getIdTarjeta(), titular).andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").isEmpty())
                .andExpect(jsonPath("$.saldo").value(3.00))
                .andExpect(jsonPath("$.porcentajeDescuento").value(0.00));
        vincular("10000001", extrano).andExpect(status().isOk());
    }

    @Test
    void lasTarjetasDeEstudianteYJubiladoVencenYDespuesNoFuncionan() throws Exception {
        String admin = bearer(UUID.randomUUID(), "ADMINISTRADOR");
        String estudiante = especial(admin, titular, "ESTUDIANTE")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuarioId").value(titular.toString()))
                .andExpect(jsonPath("$.fechaVencimiento").value(LocalDate.now().plusYears(1).toString()))
                .andReturn().getResponse().getContentAsString();
        especial(admin, titular, "JUBILADO")
                .andExpect(jsonPath("$.fechaVencimiento").value(LocalDate.now().plusYears(5).toString()));
        especial(admin, titular, "OTRO").andExpect(status().isBadRequest());

        Long id = objectMapper.readTree(estudiante).get("idTarjeta").asLong();
        desvincular(id, titular).andExpect(status().isUnprocessableEntity());

        Tarjeta tarjeta = tarjetas.findById(id).orElseThrow();
        tarjeta.setSaldo(new BigDecimal("5.00"));
        tarjeta.setFechaVencimiento(LocalDate.now().minusDays(1));
        tarjetas.saveAndFlush(tarjeta);
        cobrar(tarjeta.getNumeroTarjeta(), usoJson(UUID.randomUUID(), "0.85"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("OPERACION_INVALIDA"));
    }

    private ResultActions vincular(String numero, UUID usuario) throws Exception {
        return mvc.perform(post("/api/tarjetas").header("Authorization", bearer(usuario, "USUARIO"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"numeroTarjeta\": \"" + numero + "\"}"));
    }

    private ResultActions desvincular(Long idTarjeta, UUID usuario) throws Exception {
        return mvc.perform(post("/api/tarjetas/" + idTarjeta + "/desvincular")
                .header("Authorization", bearer(usuario, "USUARIO")));
    }

    private ResultActions especial(String admin, UUID usuario, String tipo) throws Exception {
        return mvc.perform(post("/api/tarjetas/especiales").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idUsuario\": \"" + usuario + "\", \"tipo\": \"" + tipo + "\"}"));
    }

    private Tarjeta crearConSaldo(String numero, UUID dueno, String saldo) {
        return tarjetas.saveAndFlush(Tarjeta.builder().numeroTarjeta(numero).usuarioId(dueno)
                .saldo(new BigDecimal(saldo)).porcentajeDescuento(new BigDecimal("0.00")).estado("ACTIVA")
                .fechaEmision(LocalDate.now()).build());
    }

    private ResultActions cobrar(String numero, String cuerpo) throws Exception {
        String validador = "Bearer " + firmar("simulador-validadores", "VALIDADOR");
        return mvc.perform(post("/api/tarjetas/" + numero + "/usos").header("Authorization", validador)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions acreditar(String cuerpo) throws Exception {
        return mvc.perform(post("/internal/tarjetas/acreditar").header("X-Internal-Key", CLAVE_INTERNA)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static String usoJson(UUID idOperacion, String monto) {
        return "{\"idOperacion\": \"" + idOperacion + "\", \"monto\": " + monto
                + ", \"sistema\": \"METRO\", \"estacionRuta\": \"Albrook\"}";
    }

    private static String bearer(UUID usuario, String rol) {
        return "Bearer " + firmar(usuario.toString(), rol);
    }

    private static String firmar(String sub, String rol) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("auth-service").subject(sub)
                .issuedAt(ahora).expiresAt(ahora.plusSeconds(900)).claim("roles", List.of(rol)).build();
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
