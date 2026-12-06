package com.transporte.beneficios;

import com.transporte.beneficios.client.TarjetaClient;
import com.transporte.beneficios.client.TarjetaInfo;
import com.transporte.beneficios.exception.ApiException;
import com.transporte.beneficios.service.AsignadoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BeneficiosServiceApplicationTests {

    private static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";
    private static final byte[] PDF = "%PDF-1.4\nconstancia de matricula".getBytes(StandardCharsets.US_ASCII);
    private static final ZoneId PANAMA = ZoneId.of("America/Panama");

    private final NimbusJwtEncoder encoder = NimbusJwtEncoder
            .withSecretKey(new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256")).build();

    private final UUID ana = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AsignadoService asignadoService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private TarjetaClient tarjetaClient;

    private int estudiantil;

    @BeforeEach
    void preparar() {
        jdbc.update("DELETE FROM beneficio_asignado");
        jdbc.update("DELETE FROM solicitud_beneficio");
        jdbc.update("DELETE FROM tipo_beneficio WHERE nombre NOT IN "
                + "('Descuento estudiantil', 'Jubilados y tercera edad', 'Personas con discapacidad')");
        jdbc.update("UPDATE tipo_beneficio SET activo = TRUE");
        estudiantil = jdbc.queryForObject(
                "SELECT id_tipo_beneficio FROM tipo_beneficio WHERE nombre = 'Descuento estudiantil'", Integer.class);
        reset(rabbitTemplate, tarjetaClient);
        when(tarjetaClient.obtener(anyLong(), anyString()))
                .thenAnswer(inv -> new TarjetaInfo(inv.getArgument(0), ana, "ACTIVA"));
    }

    @Test
    void elCatalogoTraeLosTiposInicialesYSoloElAdminVeLosInactivos() throws Exception {
        mockMvc.perform(get("/api/beneficios/tipos").header("Authorization", usuario(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(put("/api/beneficios/tipos/" + estudiantil).header("Authorization", administrador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Descuento estudiantil", "porcentajeDescuento": 35.50,
                                 "requisitos": "Constancia", "vigenciaMeses": 6, "activo": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porcentajeDescuento").value(35.50))
                .andExpect(jsonPath("$.activo").value(false));

        mockMvc.perform(get("/api/beneficios/tipos").header("Authorization", usuario(ana)))
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/beneficios/tipos").header("Authorization", administrador()))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void elAdministradorCreaTiposYNoSeRepitenNombres() throws Exception {
        String json = """
                {"nombre": "Funcionario publico", "porcentajeDescuento": 10, "vigenciaMeses": 12}
                """;
        mockMvc.perform(post("/api/beneficios/tipos").header("Authorization", administrador())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idTipoBeneficio").isNumber())
                .andExpect(jsonPath("$.activo").value(true));
        mockMvc.perform(post("/api/beneficios/tipos").header("Authorization", administrador())
                        .contentType(MediaType.APPLICATION_JSON).content(json.replace("Funcionario", "FUNCIONARIO")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TIPO_YA_EXISTE"));
        mockMvc.perform(post("/api/beneficios/tipos").header("Authorization", administrador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Otro\", \"porcentajeDescuento\": 150, \"vigenciaMeses\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
        mockMvc.perform(post("/api/beneficios/tipos").header("Authorization", usuario(ana))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden());
    }

    @Test
    void elUsuarioSolicitaYPuedeVerSuDocumento() throws Exception {
        JsonNode solicitud = solicitar(ana, 42L);
        long id = solicitud.path("idSolicitud").asLong();

        assertThat(solicitud.path("estado").asString()).isEqualTo("PENDIENTE");
        assertThat(solicitud.path("idTarjeta").asLong()).isEqualTo(42L);
        assertThat(solicitud.path("tipoBeneficio").path("nombre").asString()).isEqualTo("Descuento estudiantil");
        assertThat(solicitud.path("documentoUrl").asString()).isEqualTo("/api/beneficios/solicitudes/" + id + "/documento");
        verify(tarjetaClient).obtener(eq(42L), anyString());

        mockMvc.perform(get("/api/beneficios/solicitudes/" + id + "/documento").header("Authorization", usuario(ana)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(content().bytes(PDF));
        mockMvc.perform(get("/api/beneficios/solicitudes/" + id + "/documento").header("Authorization", administrador()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/beneficios/solicitudes/" + id).header("Authorization", usuario(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_NO_ENCONTRADA"));

        mockMvc.perform(get("/api/beneficios/solicitudes/mias").header("Authorization", usuario(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void elDocumentoDebeSerPdfJpgOPng() throws Exception {
        MockMultipartFile texto = new MockMultipartFile("documento", "nota.pdf", "application/pdf",
                "no soy un pdf".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/beneficios/solicitudes").file(texto)
                        .param("idTipoBeneficio", String.valueOf(estudiantil)).param("idTarjeta", "42")
                        .header("Authorization", usuario(ana)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DOCUMENTO_INVALIDO"));

        mockMvc.perform(multipart("/api/beneficios/solicitudes")
                        .param("idTipoBeneficio", String.valueOf(estudiantil)).param("idTarjeta", "42")
                        .header("Authorization", usuario(ana)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DOCUMENTO_INVALIDO"));

        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PDF, 0, grande, 0, PDF.length);
        mockMvc.perform(multipart("/api/beneficios/solicitudes")
                        .file(new MockMultipartFile("documento", "grande.pdf", "application/pdf", grande))
                        .param("idTipoBeneficio", String.valueOf(estudiantil)).param("idTarjeta", "42")
                        .header("Authorization", usuario(ana)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DOCUMENTO_INVALIDO"));

        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
        mockMvc.perform(multipart("/api/beneficios/solicitudes")
                        .file(new MockMultipartFile("documento", "carne.png", "image/png", png))
                        .param("idTipoBeneficio", String.valueOf(estudiantil)).param("idTarjeta", "42")
                        .header("Authorization", usuario(ana)))
                .andExpect(status().isCreated());
    }

    @Test
    void laTarjetaDebeExistirYSerDelUsuario() throws Exception {
        when(tarjetaClient.obtener(eq(99L), anyString())).thenReturn(new TarjetaInfo(99L, UUID.randomUUID(), "ACTIVA"));
        mockMvc.perform(solicitud(ana, 99L, estudiantil))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("TARJETA_AJENA"));

        when(tarjetaClient.obtener(eq(77L), anyString()))
                .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "TARJETA_NO_ENCONTRADA", "La tarjeta no existe"));
        mockMvc.perform(solicitud(ana, 77L, estudiantil))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("TARJETA_NO_ENCONTRADA"));

        when(tarjetaClient.obtener(eq(55L), anyString())).thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "SERVICIO_NO_DISPONIBLE", "No se pudo validar la tarjeta"));
        mockMvc.perform(solicitud(ana, 55L, estudiantil))
                .andExpect(status().isServiceUnavailable());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_beneficio", Integer.class)).isZero();
    }

    @Test
    void noSePermiteOtraSolicitudPendienteNiTiposInvalidos() throws Exception {
        solicitar(ana, 42L);
        mockMvc.perform(solicitud(ana, 42L, estudiantil))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_PENDIENTE"));

        mockMvc.perform(solicitud(ana, 43L, 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("TIPO_NO_ENCONTRADO"));

        jdbc.update("UPDATE tipo_beneficio SET activo = FALSE WHERE id_tipo_beneficio = ?", estudiantil);
        mockMvc.perform(solicitud(ana, 43L, estudiantil))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TIPO_INACTIVO"));
    }

    @Test
    void soloElAdministradorListaYResuelve() throws Exception {
        long id = solicitar(ana, 42L).path("idSolicitud").asLong();

        mockMvc.perform(get("/api/beneficios/solicitudes").param("estado", "PENDIENTE")
                        .header("Authorization", administrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].idSolicitud").value(id));
        mockMvc.perform(get("/api/beneficios/solicitudes").param("estado", "OTRO")
                        .header("Authorization", administrador()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/beneficios/solicitudes").header("Authorization", usuario(ana)))
                .andExpect(status().isForbidden());
        mockMvc.perform(resolucion(id, "{\"estado\": \"APROBADA\"}").header("Authorization", usuario(ana)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aprobarCreaElBeneficioYPublicaElEvento() throws Exception {
        long id = solicitar(ana, 42L).path("idSolicitud").asLong();
        LocalDate hoy = LocalDate.now(PANAMA);

        mockMvc.perform(resolucion(id, "{\"estado\": \"APROBADA\"}").header("Authorization", administrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADA"))
                .andExpect(jsonPath("$.idRevisor").value(admin.toString()))
                .andExpect(jsonPath("$.asignacion.estado").value("VIGENTE"))
                .andExpect(jsonPath("$.asignacion.fechaInicio").value(hoy.toString()))
                .andExpect(jsonPath("$.asignacion.fechaFin").value(hoy.plusMonths(12).toString()));

        JsonNode evento = eventoPublicado("beneficio.aprobado");
        assertThat(evento.path("tipo").asString()).isEqualTo("BeneficioAprobado");
        assertThat(evento.path("datos").path("idTarjeta").asLong()).isEqualTo(42L);
        assertThat(evento.path("datos").path("idUsuario").asString()).isEqualTo(ana.toString());
        assertThat(evento.path("datos").path("porcentajeDescuento").decimalValue()).isEqualByComparingTo("30");
        assertThat(evento.path("datos").path("fechaFin").asString()).isEqualTo(hoy.plusMonths(12).toString());

        mockMvc.perform(resolucion(id, "{\"estado\": \"APROBADA\"}").header("Authorization", administrador()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_YA_RESUELTA"));
        mockMvc.perform(solicitud(ana, 42L, estudiantil))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("BENEFICIO_VIGENTE"));

        mockMvc.perform(get("/api/beneficios/asignados/mios").header("Authorization", usuario(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].idTarjeta").value(42))
                .andExpect(jsonPath("$[0].tipoBeneficio.porcentajeDescuento").value(30.0));
    }

    @Test
    void rechazarExigeMotivoYPermiteVolverASolicitar() throws Exception {
        long id = solicitar(ana, 42L).path("idSolicitud").asLong();

        mockMvc.perform(resolucion(id, "{\"estado\": \"RECHAZADA\"}").header("Authorization", administrador()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
        mockMvc.perform(resolucion(id, "{\"estado\": \"QUIZAS\"}").header("Authorization", administrador()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(resolucion(id, "{\"estado\": \"RECHAZADA\", \"motivoRechazo\": \"Documento ilegible\"}")
                        .header("Authorization", administrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"))
                .andExpect(jsonPath("$.motivoRechazo").value("Documento ilegible"))
                .andExpect(jsonPath("$.asignacion").doesNotExist());
        verify(rabbitTemplate, never()).send(anyString(), anyString(), any(Message.class));

        solicitar(ana, 42L);
    }

    @Test
    void siRabbitMqFallaLaAprobacionSeRevierte() throws Exception {
        long id = solicitar(ana, 42L).path("idSolicitud").asLong();
        doThrow(new AmqpConnectException(new RuntimeException("sin conexion")))
                .when(rabbitTemplate).send(anyString(), anyString(), any(Message.class));

        mockMvc.perform(resolucion(id, "{\"estado\": \"APROBADA\"}").header("Authorization", administrador()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));

        assertThat(jdbc.queryForObject("SELECT estado FROM solicitud_beneficio WHERE id_solicitud = ?", String.class, id))
                .isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM beneficio_asignado", Integer.class)).isZero();
    }

    @Test
    void elAdministradorRevocaUnBeneficioVigente() throws Exception {
        long idAsignacion = aprobar(solicitar(ana, 42L).path("idSolicitud").asLong());
        reset(rabbitTemplate);

        mockMvc.perform(post("/api/beneficios/asignados/" + idAsignacion + "/revocar")
                        .header("Authorization", administrador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("REVOCADO"));

        JsonNode evento = eventoPublicado("beneficio.vencido");
        assertThat(evento.path("tipo").asString()).isEqualTo("BeneficioVencido");
        assertThat(evento.path("datos").path("motivo").asString()).isEqualTo("REVOCADO");
        assertThat(evento.path("datos").path("idTarjeta").asLong()).isEqualTo(42L);

        mockMvc.perform(post("/api/beneficios/asignados/" + idAsignacion + "/revocar")
                        .header("Authorization", administrador()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("BENEFICIO_NO_VIGENTE"));
        mockMvc.perform(get("/api/beneficios/asignados").param("estado", "REVOCADO")
                        .header("Authorization", administrador()))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void laTareaProgramadaVenceLosBeneficiosExpirados() throws Exception {
        long idAsignacion = aprobar(solicitar(ana, 42L).path("idSolicitud").asLong());
        aprobar(solicitar(ana, 43L).path("idSolicitud").asLong());
        LocalDate hoy = LocalDate.now(PANAMA);
        jdbc.update("UPDATE beneficio_asignado SET fecha_fin = ? WHERE id_asignacion = ?", hoy.minusDays(1), idAsignacion);
        reset(rabbitTemplate);

        assertThat(asignadoService.vencerExpirados()).isEqualTo(1);

        assertThat(jdbc.queryForObject("SELECT estado FROM beneficio_asignado WHERE id_asignacion = ?",
                String.class, idAsignacion)).isEqualTo("VENCIDO");
        JsonNode evento = eventoPublicado("beneficio.vencido");
        assertThat(evento.path("datos").path("motivo").asString()).isEqualTo("VENCIDO");
        assertThat(evento.path("datos").path("fecha").asString()).isEqualTo(hoy.toString());

        assertThat(asignadoService.vencerExpirados()).isZero();
        solicitar(ana, 42L);
    }

    @Test
    void sinTokenDevuelve401YHealthEsPublico() throws Exception {
        mockMvc.perform(get("/api/beneficios/tipos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private JsonNode solicitar(UUID usuario, long idTarjeta) throws Exception {
        MvcResult resultado = mockMvc.perform(solicitud(usuario, idTarjeta, estudiantil))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString());
    }

    private long aprobar(long idSolicitud) throws Exception {
        MvcResult resultado = mockMvc.perform(resolucion(idSolicitud, "{\"estado\": \"APROBADA\"}")
                        .header("Authorization", administrador()))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString())
                .path("asignacion").path("idAsignacion").asLong();
    }

    private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder solicitud(
            UUID usuario, long idTarjeta, int idTipo) {
        return (org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder) multipart(
                "/api/beneficios/solicitudes")
                .file(new MockMultipartFile("documento", "matricula.pdf", "application/pdf", PDF))
                .param("idTipoBeneficio", String.valueOf(idTipo))
                .param("idTarjeta", String.valueOf(idTarjeta))
                .header("Authorization", usuario(usuario));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder resolucion(long id, String json) {
        return put("/api/beneficios/solicitudes/" + id + "/resolucion")
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private JsonNode eventoPublicado(String routingKey) {
        ArgumentCaptor<Message> mensaje = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("transporte.eventos"), eq(routingKey), mensaje.capture());
        return objectMapper.readTree(mensaje.getValue().getBody());
    }

    private String usuario(UUID id) {
        return "Bearer " + token(id, "USUARIO");
    }

    private String administrador() {
        return "Bearer " + token(admin, "ADMINISTRADOR");
    }

    private String token(UUID sub, String rol) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("auth-service")
                .subject(sub.toString())
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(900))
                .claim("roles", List.of(rol))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
