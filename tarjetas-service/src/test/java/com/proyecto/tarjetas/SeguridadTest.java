package com.proyecto.tarjetas;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.proyecto.tarjetas.client.FamiliaClient;
import com.proyecto.tarjetas.client.TitularidadResponse;
import com.proyecto.tarjetas.config.JwtConfig;
import com.proyecto.tarjetas.config.SecurityConfig;
import com.proyecto.tarjetas.controller.InternoController;
import com.proyecto.tarjetas.controller.TarjetaController;
import com.proyecto.tarjetas.entity.Tarjeta;
import com.proyecto.tarjetas.repository.TarjetaRepository;
import com.proyecto.tarjetas.security.ErrorSeguridadHandler;
import com.proyecto.tarjetas.service.OutboxService;
import com.proyecto.tarjetas.service.TarjetaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {TarjetaController.class, InternoController.class}, properties = {
        "jwt.secret=" + SeguridadTest.SECRETO,
        "internal.api-key=" + SeguridadTest.CLAVE_INTERNA})
@Import({SecurityConfig.class, JwtConfig.class, ErrorSeguridadHandler.class, TarjetaService.class})
class SeguridadTest {

    static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";
    static final String CLAVE_INTERNA = "clave-interna-de-pruebas";

    private static final UUID ANA = UUID.randomUUID();
    private static final long TARJETA = 42L;
    private static final String USO = "{\"idOperacion\": \"" + UUID.randomUUID() + "\", \"monto\": 0.35}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TarjetaRepository repository;

    @MockitoBean
    private OutboxService outbox;

    @MockitoBean
    private FamiliaClient familiaClient;

    @BeforeEach
    void preparar() {
        Tarjeta tarjeta = Tarjeta.builder().idTarjeta(TARJETA).numeroTarjeta("100").usuarioId(ANA)
                .saldo(new BigDecimal("5.00")).estado("ACTIVA")
                .porcentajeDescuento(new BigDecimal("0.00")).build();
        when(repository.findById(TARJETA)).thenReturn(Optional.of(tarjeta));
        when(repository.findByNumeroTarjeta("100")).thenReturn(Optional.of(tarjeta));
        when(repository.findByUsuarioId(ANA)).thenReturn(List.of(tarjeta));
        when(repository.save(any(Tarjeta.class))).thenAnswer(i -> i.getArgument(0));
        when(repository.saveAndFlush(any(Tarjeta.class))).thenAnswer(i -> i.getArgument(0));
        when(familiaClient.titularidad(any(), any()))
                .thenAnswer(i -> new TitularidadResponse(i.getArgument(0), false, null, List.of()));
    }

    @Test
    void sinTokenConOtroEmisorVencidoOConOtraFirmaDevuelve401() throws Exception {
        mvc.perform(get("/api/tarjetas"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));

        String otroEmisor = token(SECRETO, "otro", ANA, "USUARIO", Instant.now().plusSeconds(900));
        String vencido = token(SECRETO, "auth-service", ANA, "USUARIO", Instant.now().minusSeconds(600));
        String otraFirma = token("otro-secreto-distinto-de-32-caracteres!!", "auth-service", ANA, "USUARIO",
                Instant.now().plusSeconds(900));
        for (String t : List.of(otroEmisor, vencido, otraFirma)) {
            mvc.perform(get("/api/tarjetas").header("Authorization", t)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void vincularUsaElSubDelTokenEIgnoraElUsuarioDelCuerpo() throws Exception {
        Tarjeta anonima = Tarjeta.builder().idTarjeta(7L).numeroTarjeta("20000002")
                .saldo(new BigDecimal("1.00")).estado("ACTIVA").porcentajeDescuento(new BigDecimal("0.00")).build();
        when(repository.findByNumeroTarjeta("20000002")).thenReturn(Optional.of(anonima));
        String cuerpo = """
                {"numeroTarjeta": "20000002", "usuarioId": "%s", "saldo": 500}
                """.formatted(UUID.randomUUID());

        mvc.perform(post("/api/tarjetas").header("Authorization", bearer(ANA, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk());

        ArgumentCaptor<Tarjeta> guardada = ArgumentCaptor.forClass(Tarjeta.class);
        verify(repository).saveAndFlush(guardada.capture());
        assertEquals(ANA, guardada.getValue().getUsuarioId());
        assertEquals(new BigDecimal("1.00"), guardada.getValue().getSaldo());
    }

    @Test
    void elUsuarioListaSoloLoSuyoYElAdministradorTodo() throws Exception {
        mvc.perform(get("/api/tarjetas").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isOk());
        verify(repository).findByUsuarioId(ANA);
        verify(repository, never()).findAll();

        mvc.perform(get("/api/tarjetas").header("Authorization", bearer(UUID.randomUUID(), "ADMINISTRADOR")))
                .andExpect(status().isOk());
        verify(repository).findAll();
    }

    @Test
    void detalleYSaldoSoloParaElDuenoOElAdministrador() throws Exception {
        for (String ruta : List.of("/api/tarjetas/" + TARJETA, "/api/tarjetas/" + TARJETA + "/saldo")) {
            mvc.perform(get(ruta).header("Authorization", bearer(ANA, "USUARIO")))
                    .andExpect(status().isOk());
            mvc.perform(get(ruta).header("Authorization", bearer(UUID.randomUUID(), "ADMINISTRADOR")))
                    .andExpect(status().isOk());
            mvc.perform(get(ruta).header("Authorization", bearer(UUID.randomUUID(), "USUARIO")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        }
    }

    @Test
    void beneficiosValidaLaTarjetaPorSuId() throws Exception {
        mvc.perform(get("/api/tarjetas/42").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(content().json(
                        "{\"idTarjeta\":42,\"usuarioId\":\"" + ANA + "\",\"estado\":\"ACTIVA\"}"));
        mvc.perform(get("/api/tarjetas/42").header("Authorization", bearer(UUID.randomUUID(), "USUARIO")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/tarjetas/99").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/tarjetas/abc").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void soloElValidadorRegistraUsos() throws Exception {
        for (String rol : List.of("USUARIO", "ADMINISTRADOR")) {
            mvc.perform(post("/api/tarjetas/100/usos").header("Authorization", bearer(ANA, rol))
                            .contentType(MediaType.APPLICATION_JSON).content(USO))
                    .andExpect(status().isForbidden());
        }
        // el sub del validador es el id del cliente, no un UUID
        String validador = "Bearer " + firmar(SECRETO, "auth-service", "simulador-validadores", "VALIDADOR",
                Instant.now().plusSeconds(900));
        mvc.perform(post("/api/tarjetas/100/usos").header("Authorization", validador)
                        .contentType(MediaType.APPLICATION_JSON).content(USO))
                .andExpect(status().isOk());
        mvc.perform(get("/api/tarjetas").header("Authorization", validador))
                .andExpect(status().isForbidden());
    }

    @Test
    void elDuenoDeLaTarjetaSoloSeConsultaConLaClaveInterna() throws Exception {
        String ruta = "/internal/tarjetas/" + TARJETA;

        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).header("Authorization", bearer(ANA, "ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        mvc.perform(get(ruta).header("X-Internal-Key", CLAVE_INTERNA))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"idTarjeta\":" + TARJETA + ",\"idUsuario\":\"" + ANA
                        + "\",\"estado\":\"ACTIVA\",\"saldo\":5.00,\"fechaVencimiento\":null}", true));
        mvc.perform(get("/internal/tarjetas/99").header("X-Internal-Key", CLAVE_INTERNA))
                .andExpect(status().isNotFound());
    }

    @Test
    void acreditarExigeLaClaveInternaAunqueHayaToken() throws Exception {
        String cuerpo = "{\"idTarjeta\": %d, \"monto\": 10, \"referencia\": \"REC-1\"}".formatted(TARJETA);

        mvc.perform(post("/internal/tarjetas/acreditar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/tarjetas/acreditar").header("X-Internal-Key", "incorrecta")
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/tarjetas/acreditar").header("Authorization", bearer(ANA, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());
        verify(repository, never()).save(any());

        mvc.perform(post("/internal/tarjetas/acreditar").header("X-Internal-Key", CLAVE_INTERNA)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoNuevo").value(15.00));
    }

    private static String bearer(UUID sub, String rol) {
        return token(SECRETO, "auth-service", sub, rol, Instant.now().plusSeconds(900));
    }

    private static String token(String secreto, String emisor, UUID sub, String rol, Instant expira) {
        return "Bearer " + firmar(secreto, emisor, sub.toString(), rol, expira);
    }

    private static String firmar(String secreto, String emisor, String sub, String rol, Instant expira) {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(emisor).subject(sub)
                .issuedAt(expira.minusSeconds(900)).expiresAt(expira).claim("roles", List.of(rol)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
