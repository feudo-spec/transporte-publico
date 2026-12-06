package com.transporte.usuarios;

import com.transporte.usuarios.messaging.UsuarioRegistradoListener;
import com.transporte.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UsuariosServiceApplicationTests {

    private static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";

    private final NimbusJwtEncoder encoder = NimbusJwtEncoder
            .withSecretKey(new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256")).build();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRegistradoListener listener;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void limpiar() {
        usuarioRepository.deleteAll();
        reset(rabbitTemplate);
    }

    @Test
    void eventoUsuarioRegistradoCreaElPerfil() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");

        mockMvc.perform(get("/api/usuarios/me").header("Authorization", bearer(id, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUsuario").value(id.toString()))
                .andExpect(jsonPath("$.cedula").value("8-123-456"))
                .andExpect(jsonPath("$.fechaNacimiento").value("2000-05-17"))
                .andExpect(jsonPath("$.correo").value("ana@mail.com"))
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
    }

    @Test
    void eventoRepetidoNoDuplicaElPerfil() {
        UUID id = UUID.randomUUID();
        listener.recibir(eventoRegistrado(id, "8-123-456", "ana@mail.com"));
        listener.recibir(eventoRegistrado(id, "8-123-456", "ana@mail.com"));

        assertThat(usuarioRepository.count()).isEqualTo(1);
    }

    @Test
    void eventoConCedulaDeOtroUsuarioVaALaDlq() {
        registrar("8-123-456", "ana@mail.com");

        assertThatThrownBy(() -> listener.recibir(eventoRegistrado(UUID.randomUUID(), "8-123-456", "otra@mail.com")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThat(usuarioRepository.count()).isEqualTo(1);
    }

    @Test
    void eventoIncompletoVaALaDlq() {
        Message mensaje = MessageBuilder.withBody("{\"datos\": {\"cedula\": \"8-1-1\"}}".getBytes(StandardCharsets.UTF_8)).build();

        assertThatThrownBy(() -> listener.recibir(mensaje)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void usuarioActualizaSuPerfil() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");

        mockMvc.perform(put("/api/usuarios/me").header("Authorization", bearer(id, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombres": "Ana María", "apellidos": "Pérez", "fechaNacimiento": "2000-05-18",
                                 "telefono": "6111-1111"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombres").value("Ana María"))
                .andExpect(jsonPath("$.fechaNacimiento").value("2000-05-18"))
                .andExpect(jsonPath("$.telefono").value("6111-1111"))
                .andExpect(jsonPath("$.cedula").value("8-123-456"));
    }

    @Test
    void actualizarConDatosInvalidosDevuelve400() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");

        mockMvc.perform(put("/api/usuarios/me").header("Authorization", bearer(id, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"\", \"apellidos\": \"Pérez\", \"fechaNacimiento\": \"2999-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void perfilSinEventoProcesadoDevuelve404() throws Exception {
        mockMvc.perform(get("/api/usuarios/me").header("Authorization", bearer(UUID.randomUUID(), "USUARIO")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PERFIL_NO_ENCONTRADO"));
    }

    @Test
    void sinTokenOConEmisorDistintoDevuelve401() throws Exception {
        mockMvc.perform(get("/api/usuarios/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));

        String tokenAjeno = "Bearer " + token(UUID.randomUUID().toString(), "otro-emisor", "USUARIO");
        mockMvc.perform(get("/api/usuarios/me").header("Authorization", tokenAjeno))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioNormalNoPuedeUsarEndpointsDeAdministrador() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");

        mockMvc.perform(get("/api/usuarios").header("Authorization", bearer(id, "USUARIO")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mockMvc.perform(post("/api/usuarios/" + id + "/desactivar").header("Authorization", bearer(id, "USUARIO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorListaConFiltrosYPaginacion() throws Exception {
        registrar("8-111-111", "uno@mail.com");
        registrar("8-222-222", "dos@mail.com");
        UUID tres = registrar("8-333-333", "tres@mail.com");
        String admin = bearer(UUID.randomUUID(), "ADMINISTRADOR");

        mockMvc.perform(get("/api/usuarios").param("tamano", "2").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(2))
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2));

        mockMvc.perform(get("/api/usuarios").param("cedula", "8-333-333").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].idUsuario").value(tres.toString()));

        mockMvc.perform(get("/api/usuarios").param("estado", "DESACTIVADO").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));

        mockMvc.perform(get("/api/usuarios").param("estado", "OTRO").header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void administradorConsultaUnUsuario() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");
        String admin = bearer(UUID.randomUUID(), "ADMINISTRADOR");

        mockMvc.perform(get("/api/usuarios/" + id).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("ana@mail.com"));
        mockMvc.perform(get("/api/usuarios/" + UUID.randomUUID()).header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("USUARIO_NO_ENCONTRADO"));
        mockMvc.perform(get("/api/usuarios/no-es-uuid").header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void desactivarPublicaElEventoYBloqueaElPerfil() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");
        String admin = bearer(UUID.randomUUID(), "ADMINISTRADOR");

        mockMvc.perform(post("/api/usuarios/" + id + "/desactivar").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DESACTIVADO"));

        ArgumentCaptor<Message> mensaje = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("transporte.eventos"), eq("usuario.desactivado"), mensaje.capture());
        JsonNode evento = objectMapper.readTree(mensaje.getValue().getBody());
        assertThat(evento.path("tipo").asString()).isEqualTo("UsuarioDesactivado");
        assertThat(evento.path("version").asInt()).isEqualTo(1);
        assertThat(evento.path("datos").path("idUsuario").asString()).isEqualTo(id.toString());
        assertThat(evento.path("datos").path("desactivadoEn").asString()).isNotBlank();

        mockMvc.perform(post("/api/usuarios/" + id + "/desactivar").header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("USUARIO_YA_DESACTIVADO"));

        mockMvc.perform(put("/api/usuarios/me").header("Authorization", bearer(id, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombres\": \"Ana\", \"apellidos\": \"Pérez\", \"fechaNacimiento\": \"2000-05-17\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("USUARIO_DESACTIVADO"));
    }

    @Test
    void siRabbitMqFallaLaDesactivacionSeRevierte() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");
        doThrow(new AmqpConnectException(new RuntimeException("sin conexion")))
                .when(rabbitTemplate).send(anyString(), anyString(), any(Message.class));

        mockMvc.perform(post("/api/usuarios/" + id + "/desactivar")
                        .header("Authorization", bearer(UUID.randomUUID(), "ADMINISTRADOR")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));

        assertThat(usuarioRepository.findById(id).orElseThrow().getEstado()).isEqualTo("ACTIVO");
    }

    @Test
    void busquedaInternaPorCedulaDevuelveSoloDatosBasicos() throws Exception {
        UUID id = registrar("8-123-456", "ana@mail.com");
        String token = bearer(UUID.randomUUID(), "USUARIO");

        mockMvc.perform(get("/internal/usuarios/cedula/8-123-456").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idUsuario").value(id.toString()))
                .andExpect(jsonPath("$.nombres").value("Ana"))
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.correo").doesNotExist())
                .andExpect(jsonPath("$.telefono").doesNotExist());

        mockMvc.perform(get("/internal/usuarios/cedula/0-000-000").header("Authorization", token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("USUARIO_NO_ENCONTRADO"));

        mockMvc.perform(get("/internal/usuarios/cedula/8-123-456"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void buscarVariosPorIdDevuelveSoloLosQueExisten() throws Exception {
        UUID ana = registrar("8-111-111", "ana2@mail.com");
        UUID beto = registrar("8-222-222", "beto2@mail.com");
        String token = bearer(UUID.randomUUID(), "USUARIO");

        mockMvc.perform(get("/internal/usuarios").param("ids", ana.toString(), beto.toString(), UUID.randomUUID().toString())
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.idUsuario == '" + beto + "')].cedula").value("8-222-222"))
                .andExpect(jsonPath("$[0].correo").doesNotExist());

        mockMvc.perform(get("/internal/usuarios").param("ids", ana.toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthEsPublico() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        verify(rabbitTemplate, never()).send(anyString(), anyString(), any(Message.class));
    }

    private UUID registrar(String cedula, String correo) {
        UUID id = UUID.randomUUID();
        listener.recibir(eventoRegistrado(id, cedula, correo));
        return id;
    }

    private Message eventoRegistrado(UUID id, String cedula, String correo) {
        String json = """
                {"eventId": "%s", "tipo": "UsuarioRegistrado", "version": 1, "ocurridoEn": "2026-11-15T12:30:00Z",
                 "datos": {"idUsuario": "%s", "correo": "%s", "cedula": "%s", "nombres": "Ana",
                           "apellidos": "Pérez", "fechaNacimiento": "2000-05-17", "telefono": "6000-0000"}}
                """.formatted(UUID.randomUUID(), id, correo, cedula);
        return MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8)).build();
    }

    private String bearer(UUID idUsuario, String rol) {
        return "Bearer " + token(idUsuario.toString(), "auth-service", rol);
    }

    private String token(String sub, String emisor, String rol) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(emisor)
                .subject(sub)
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(900))
                .claim("roles", List.of(rol))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
