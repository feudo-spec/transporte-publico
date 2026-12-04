package com.transporte.familia;

import com.sun.net.httpserver.HttpServer;
import com.transporte.familia.repository.FamiliaRepository;
import com.transporte.familia.repository.FamiliaUsuarioRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FamiliaServiceApplicationTests {

    private static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";

    private static final UUID ANA = UUID.randomUUID();
    private static final UUID LUIS = UUID.randomUUID();
    private static final UUID EXTRANO = UUID.randomUUID();

    private final NimbusJwtEncoder encoder = NimbusJwtEncoder
            .withSecretKey(new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256")).build();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FamiliaRepository familias;

    @Autowired
    private FamiliaUsuarioRepository usuarios;

    /** usuarios-service falso: todos activos salvo los que una prueba configure en RESPUESTAS. */
    private static final Map<String, Respuesta> RESPUESTAS = new ConcurrentHashMap<>();
    private static final Map<String, UUID> CEDULAS = new ConcurrentHashMap<>();
    private static final List<String> LLAMADAS = new CopyOnWriteArrayList<>();
    private static final HttpServer USUARIOS = iniciarUsuarios();

    private record Respuesta(int estado, String cuerpo) {
    }

    @DynamicPropertySource
    static void urlDeUsuarios(DynamicPropertyRegistry registry) {
        registry.add("usuarios-service.url", () -> "http://localhost:" + USUARIOS.getAddress().getPort());
        // el mismo servidor falso responde tambien lo de recargas-service
        registry.add("recargas-service.url", () -> "http://localhost:" + USUARIOS.getAddress().getPort());
    }

    @AfterAll
    static void detenerUsuarios() {
        USUARIOS.stop(0);
    }

    @BeforeEach
    void limpiar() {
        usuarios.deleteAll();
        familias.deleteAll();
        RESPUESTAS.clear();
        LLAMADAS.clear();
    }

    @Test
    void seConsultaElUsuarioReenviandoElTokenAntesDeAgregarlo() throws Exception {
        long id = idDe(crear(ANA));

        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());

        assertThat(LLAMADAS).hasSize(1);
        assertThat(LLAMADAS.get(0)).startsWith("GET /internal/usuarios/cedula/" + cedula(LUIS) + " Bearer ey");
    }

    @Test
    void unUsuarioInexistenteResponde404YNoSeAgrega() throws Exception {
        long id = idDe(crear(ANA));
        RESPUESTAS.put(LUIS.toString(), new Respuesta(404, "{\"mensaje\": \"Usuario no encontrado\"}"));

        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("USUARIO_NO_ENCONTRADO"));
        assertThat(usuarios.findByFamiliaIdOrderById(id)).hasSize(1);
    }

    @Test
    void unUsuarioInactivoResponde422YNoSeAgrega() throws Exception {
        long id = idDe(crear(ANA));
        RESPUESTAS.put(LUIS.toString(), new Respuesta(200, usuario(LUIS, "DESACTIVADO")));

        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("USUARIO_INACTIVO"));
        assertThat(usuarios.findByFamiliaIdOrderById(id)).hasSize(1);
    }

    @Test
    void siUsuariosFallaResponde503YNoSeAgrega() throws Exception {
        long id = idDe(crear(ANA));

        for (Respuesta falla : List.of(new Respuesta(500, "{}"), new Respuesta(401, "{}"),
                new Respuesta(200, "{}"), new Respuesta(200, "esto no es json"))) {
            RESPUESTAS.put(LUIS.toString(), falla);
            agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"));
        }
        assertThat(usuarios.findByFamiliaIdOrderById(id)).hasSize(1);
    }

    @Test
    void sinPermisoNoSeConsultaAUsuarios() throws Exception {
        long id = idDe(crear(ANA));

        agregar(id, LUIS, EXTRANO, "USUARIO").andExpect(status().isForbidden());
        agregar(999, LUIS, ANA, "USUARIO").andExpect(status().isNotFound());

        assertThat(LLAMADAS).isEmpty();
    }

    private static String usuario(UUID id, String estado) {
        return "{\"idUsuario\": \"" + id + "\", \"cedula\": \"" + cedula(id) + "\", \"nombres\": \"Juan\", "
                + "\"apellidos\": \"Pérez\", \"estado\": \"" + estado + "\"}";
    }

    private static String cedula(UUID id) {
        String cedula = "8-" + Integer.toHexString(id.hashCode());
        CEDULAS.put(cedula, id);
        return cedula;
    }

    private static List<UUID> ids(String consulta) {
        // Feign manda el parametro repetido: ids=a&ids=b
        return java.util.Arrays.stream(consulta.split("&"))
                .flatMap(par -> java.util.Arrays.stream(par.substring(par.indexOf('=') + 1).split(",")))
                .map(UUID::fromString).toList();
    }

    private static String listaUsuarios(String consulta) {
        return ids(consulta).stream().map(id -> usuario(id, "ACTIVO"))
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private static String listaRecargado(String consulta) {
        return ids(consulta).stream().map(id -> "{\"usuarioId\": \"" + id + "\", \"recargado\": 12.50}")
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private static HttpServer iniciarUsuarios() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/", intercambio -> {
                String ruta = intercambio.getRequestURI().getPath();
                String consulta = intercambio.getRequestURI().getQuery();
                LLAMADAS.add(intercambio.getRequestMethod() + " " + ruta + (consulta == null ? "" : "?" + consulta)
                        + " " + intercambio.getRequestHeaders().getFirst("Authorization"));
                Respuesta respuesta;
                if (ruta.equals("/internal/usuarios")) {
                    respuesta = RESPUESTAS.getOrDefault("usuarios", new Respuesta(200, listaUsuarios(consulta)));
                } else if (ruta.equals("/internal/recargas/recargado-mes")) {
                    respuesta = RESPUESTAS.getOrDefault("recargas", new Respuesta(200, listaRecargado(consulta)));
                } else {
                    UUID usuario = CEDULAS.get(ruta.substring(ruta.lastIndexOf('/') + 1));
                    respuesta = usuario == null
                            ? new Respuesta(404, "{}")
                            : RESPUESTAS.getOrDefault(usuario.toString(), new Respuesta(200, usuario(usuario, "ACTIVO")));
                }
                byte[] cuerpo = respuesta.cuerpo().getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().add("Content-Type", "application/json");
                intercambio.sendResponseHeaders(respuesta.estado(), cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
                intercambio.close();
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void miaDevuelveLaFamiliaConNombreCedulaYRecargadoDelMes() throws Exception {
        long id = idDe(crear(ANA));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());
        LLAMADAS.clear();

        pedir(get("/api/familias/mia"), ANA, "USUARIO").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.miembros.length()").value(2))
                .andExpect(jsonPath("$.miembros[0].esTitular").value(true))
                .andExpect(jsonPath("$.miembros[0].nombre").value("Juan Pérez"))
                .andExpect(jsonPath("$.miembros[0].recargadoEsteMes").doesNotExist())
                .andExpect(jsonPath("$.miembros[1].usuarioId").value(LUIS.toString()))
                .andExpect(jsonPath("$.miembros[1].cedula").value(cedula(LUIS)))
                .andExpect(jsonPath("$.miembros[1].limiteMensualRecarga").value(30))
                .andExpect(jsonPath("$.miembros[1].recargadoEsteMes").value(12.5));

        // a recargas solo se le preguntan los dependientes, y a los dos servicios con el token del usuario
        assertThat(LLAMADAS).hasSize(2);
        assertThat(LLAMADAS).anyMatch(l -> l.startsWith("GET /internal/recargas/recargado-mes?usuarios=" + LUIS + " Bearer ey"));
        assertThat(LLAMADAS).anyMatch(l -> l.startsWith("GET /internal/usuarios?ids=") && l.contains(" Bearer ey"));
    }

    @Test
    void miaParaQuienNoEsTitularDevuelve404() throws Exception {
        long id = idDe(crear(ANA));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());

        for (UUID usuario : List.of(LUIS, EXTRANO)) {
            pedir(get("/api/familias/mia"), usuario, "USUARIO").andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.codigo").value("NO_ES_TITULAR"));
        }
    }

    @Test
    void siUsuariosORecargasFallanMiaRespondeSinEsosDatos() throws Exception {
        long id = idDe(crear(ANA));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());
        RESPUESTAS.put("usuarios", new Respuesta(500, "{}"));
        RESPUESTAS.put("recargas", new Respuesta(503, "{}"));

        pedir(get("/api/familias/mia"), ANA, "USUARIO").andExpect(status().isOk())
                .andExpect(jsonPath("$.miembros.length()").value(2))
                .andExpect(jsonPath("$.miembros[1].limiteMensualRecarga").value(30))
                .andExpect(jsonPath("$.miembros[1].nombre").doesNotExist())
                .andExpect(jsonPath("$.miembros[1].recargadoEsteMes").doesNotExist());
    }

    @Test
    void crearDejaAlUsuarioDelTokenComoTitular() throws Exception {
        crear(ANA).andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Familia Pérez"))
                .andExpect(jsonPath("$.fechaCreacion").exists())
                .andExpect(jsonPath("$.titularId").value(ANA.toString()))
                .andExpect(jsonPath("$.miembros[0].esTitular").value(true));

        crear(ANA).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("USUARIO_YA_EN_FAMILIA"));
    }

    @Test
    void elMiembroGuardaParentescoRolYFechaDeAlta() throws Exception {
        long id = idDe(crear(ANA));

        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.miembros[0].rolEnGrupo").value("TITULAR"))
                .andExpect(jsonPath("$.miembros[0].parentesco").isEmpty())
                .andExpect(jsonPath("$.miembros[1].usuarioId").value(LUIS.toString()))
                .andExpect(jsonPath("$.miembros[1].rolEnGrupo").value("DEPENDIENTE"))
                .andExpect(jsonPath("$.miembros[1].parentesco").value("HIJO"))
                .andExpect(jsonPath("$.miembros[1].fechaAlta").exists());

        pedir(json(post("/api/familias/" + id + "/miembros"),
                "{\"cedula\": \"" + cedula(EXTRANO) + "\", \"parentesco\": \"PRIMO\", \"limiteMensualRecarga\": 30}"),
                ANA, "USUARIO")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void unaCedulaQueNoExisteResponde404() throws Exception {
        long id = idDe(crear(ANA));

        pedir(json(post("/api/familias/" + id + "/miembros"),
                "{\"cedula\": \"0-000-000\", \"parentesco\": \"HIJO\", \"limiteMensualRecarga\": 30}"),
                ANA, "USUARIO")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("USUARIO_NO_ENCONTRADO"));
    }

    @Test
    void soloElTitularOElAdministradorAgreganMiembros() throws Exception {
        long id = idDe(crear(ANA));

        agregar(id, LUIS, EXTRANO, "USUARIO").andExpect(status().isForbidden());
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated())
                .andExpect(jsonPath("$.miembros.length()").value(2))
                .andExpect(jsonPath("$.miembros[1].esTitular").value(false));
        // un miembro que no es titular tampoco puede, y nadie entra dos veces
        agregar(id, EXTRANO, LUIS, "USUARIO").andExpect(status().isForbidden());
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isConflict());
        crear(LUIS).andExpect(status().isConflict());
        agregar(id, EXTRANO, UUID.randomUUID(), "ADMINISTRADOR").andExpect(status().isCreated());
        agregar(999, UUID.randomUUID(), ANA, "USUARIO").andExpect(status().isNotFound());
    }

    @Test
    void consultaDeFamiliaYTitularidadRespetaPermisos() throws Exception {
        long id = idDe(crear(ANA));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());

        pedir(get("/api/familias/" + id), LUIS, "USUARIO").andExpect(status().isOk());
        pedir(get("/api/familias/" + id), EXTRANO, "USUARIO").andExpect(status().isForbidden());
        pedir(get("/api/familias/999"), ANA, "USUARIO").andExpect(status().isNotFound());

        pedir(get("/api/familias/titular/" + ANA), ANA, "USUARIO").andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        pedir(get("/api/familias/titular/" + ANA), LUIS, "USUARIO").andExpect(status().isForbidden());
        pedir(get("/api/familias/titular/" + LUIS), LUIS, "USUARIO").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NO_ES_TITULAR"));
    }

    @Test
    void endpointInternoRespondeSeaONoTitular() throws Exception {
        long id = idDe(crear(ANA));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());

        pedir(get("/internal/familia/titular/" + ANA), EXTRANO, "USUARIO").andExpect(status().isOk())
                .andExpect(jsonPath("$.esTitular").value(true))
                .andExpect(jsonPath("$.familiaId").value(id))
                .andExpect(jsonPath("$.dependientes[0]").value(LUIS.toString()));
        pedir(get("/internal/familia/titular/" + LUIS), LUIS, "USUARIO").andExpect(status().isOk())
                .andExpect(jsonPath("$.esTitular").value(false))
                .andExpect(jsonPath("$.dependientes").isEmpty());
        mvc.perform(get("/internal/familia/titular/" + ANA)).andExpect(status().isUnauthorized());
    }

    @Test
    void endpointInternoDevuelveElLimiteSoloDeLosDependientes() throws Exception {
        long id = idDe(crear(ANA));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated())
                .andExpect(jsonPath("$.miembros[1].limiteMensualRecarga").value(30.00));

        pedir(get("/internal/familia/miembros/" + LUIS), ANA, "USUARIO").andExpect(status().isOk())
                .andExpect(jsonPath("$.esDependiente").value(true))
                .andExpect(jsonPath("$.familiaId").value(id))
                .andExpect(jsonPath("$.limiteMensualRecarga").value(30.00));
        for (UUID noDependiente : List.of(ANA, EXTRANO)) {
            pedir(get("/internal/familia/miembros/" + noDependiente), ANA, "USUARIO").andExpect(status().isOk())
                    .andExpect(jsonPath("$.esDependiente").value(false))
                    .andExpect(jsonPath("$.limiteMensualRecarga").isEmpty());
        }
        mvc.perform(get("/internal/familia/miembros/" + LUIS)).andExpect(status().isUnauthorized());
    }

    @Test
    void elLimiteEsObligatorioYEstaEntre1Y500() throws Exception {
        long id = idDe(crear(ANA));
        for (String limite : List.of("null", "0.99", "500.01", "10.005")) {
            pedir(json(post("/api/familias/" + id + "/miembros"),
                    "{\"cedula\": \"" + cedula(LUIS) + "\", \"parentesco\": \"HIJO\", \"limiteMensualRecarga\": " + limite + "}"), ANA, "USUARIO")
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void validacionesYSeguridad() throws Exception {
        pedir(json(post("/api/familias"), "{\"nombre\": \"  \"}"), ANA, "USUARIO")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("VALIDACION"));
        pedir(json(post("/api/familias/1/miembros"), "{}"), ANA, "USUARIO").andExpect(status().isBadRequest());
        pedir(get("/api/familias/titular/no-es-uuid"), ANA, "USUARIO").andExpect(status().isBadRequest());
        pedir(get("/api/familias/1"), ANA, "VALIDADOR").andExpect(status().isForbidden());
        mvc.perform(get("/api/familias/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void elTitularEditaElLimite() throws Exception {
        long id = familiaConLuis();

        pedir(cambiarLimite(id, LUIS, "50.00"), ANA, "USUARIO").andExpect(status().isOk())
                .andExpect(jsonPath("$.miembros[1].limiteMensualRecarga").value(50.00));
        for (String extremo : List.of("1", "500.00")) {
            pedir(cambiarLimite(id, LUIS, extremo), ANA, "USUARIO").andExpect(status().isOk());
        }
        pedir(get("/internal/familia/miembros/" + LUIS), ANA, "USUARIO")
                .andExpect(jsonPath("$.limiteMensualRecarga").value(500.00));
    }

    @Test
    void unLimiteInvalidoResponde422YNoCambiaNada() throws Exception {
        long id = familiaConLuis();

        for (String limite : List.of("0.99", "0", "-5", "500.01", "10.005", "null")) {
            pedir(cambiarLimite(id, LUIS, limite), ANA, "USUARIO").andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.codigo").value("LIMITE_INVALIDO"));
        }
        pedir(json(patch("/api/familias/" + id + "/miembros/" + LUIS), "{}"), ANA, "USUARIO")
                .andExpect(status().isUnprocessableContent());
        pedir(get("/internal/familia/miembros/" + LUIS), ANA, "USUARIO")
                .andExpect(jsonPath("$.limiteMensualRecarga").value(30.00));
    }

    @Test
    void eliminarMiembroLoDejaLibre() throws Exception {
        long id = familiaConLuis();

        pedir(delete("/api/familias/" + id + "/miembros/" + LUIS), ANA, "USUARIO")
                .andExpect(status().isNoContent());

        pedir(get("/internal/familia/miembros/" + LUIS), ANA, "USUARIO")
                .andExpect(jsonPath("$.esDependiente").value(false));
        pedir(delete("/api/familias/" + id + "/miembros/" + LUIS), ANA, "USUARIO")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value("MIEMBRO_NO_ENCONTRADO"));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());
    }

    @Test
    void noSePuedeEliminarNiPonerLimiteAlTitular() throws Exception {
        long id = familiaConLuis();

        for (String rol : List.of("USUARIO", "ADMINISTRADOR")) {
            UUID solicitante = rol.equals("USUARIO") ? ANA : EXTRANO;
            pedir(delete("/api/familias/" + id + "/miembros/" + ANA), solicitante, rol)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.codigo").value("OPERACION_SOBRE_TITULAR"));
            pedir(cambiarLimite(id, ANA, "50"), solicitante, rol).andExpect(status().isConflict());
        }
        pedir(get("/api/familias/" + id), ANA, "USUARIO").andExpect(jsonPath("$.titularId").value(ANA.toString()))
                .andExpect(jsonPath("$.miembros.length()").value(2));
    }

    @Test
    void eliminarFamiliaBorraTambienSusMiembros() throws Exception {
        long id = familiaConLuis();
        long otra = idDe(crear(EXTRANO));

        pedir(delete("/api/familias/" + id), ANA, "USUARIO").andExpect(status().isNoContent());

        pedir(get("/api/familias/" + id), ANA, "ADMINISTRADOR").andExpect(status().isNotFound());
        assertThat(usuarios.findByFamiliaIdOrderById(id)).isEmpty();
        assertThat(usuarios.findByFamiliaIdOrderById(otra)).hasSize(1);
        crear(ANA).andExpect(status().isCreated());
        crear(LUIS).andExpect(status().isCreated());
    }

    @Test
    void soloElTitularDeEsaFamiliaModificaOElimina() throws Exception {
        long id = familiaConLuis();
        crear(EXTRANO).andExpect(status().isCreated());

        // un dependiente y el titular de otra familia
        for (UUID sinPermiso : List.of(LUIS, EXTRANO)) {
            pedir(cambiarLimite(id, LUIS, "50"), sinPermiso, "USUARIO").andExpect(status().isForbidden());
            pedir(delete("/api/familias/" + id + "/miembros/" + LUIS), sinPermiso, "USUARIO")
                    .andExpect(status().isForbidden());
            pedir(delete("/api/familias/" + id), sinPermiso, "USUARIO").andExpect(status().isForbidden());
        }
        pedir(delete("/api/familias/" + id), ANA, "VALIDADOR").andExpect(status().isForbidden());
        mvc.perform(delete("/api/familias/" + id)).andExpect(status().isUnauthorized());
        assertThat(usuarios.findByFamiliaIdOrderById(id)).hasSize(2);
    }

    @Test
    void elAdministradorPuedeEditarYEliminar() throws Exception {
        long id = familiaConLuis();
        UUID admin = UUID.randomUUID();

        pedir(cambiarLimite(id, LUIS, "75.50"), admin, "ADMINISTRADOR").andExpect(status().isOk());
        pedir(delete("/api/familias/" + id + "/miembros/" + LUIS), admin, "ADMINISTRADOR")
                .andExpect(status().isNoContent());
        pedir(delete("/api/familias/" + id), admin, "ADMINISTRADOR").andExpect(status().isNoContent());
        assertThat(familias.count()).isZero();
    }

    @Test
    void familiaOMiembroInexistenteResponde404() throws Exception {
        long id = familiaConLuis();

        pedir(cambiarLimite(999, LUIS, "50"), ANA, "USUARIO").andExpect(status().isNotFound());
        pedir(cambiarLimite(id, EXTRANO, "50"), ANA, "USUARIO").andExpect(status().isNotFound());
        pedir(delete("/api/familias/999/miembros/" + LUIS), ANA, "USUARIO").andExpect(status().isNotFound());
        pedir(delete("/api/familias/999"), ANA, "USUARIO").andExpect(status().isNotFound());
    }

    private long familiaConLuis() throws Exception {
        long id = idDe(crear(ANA));
        agregar(id, LUIS, ANA, "USUARIO").andExpect(status().isCreated());
        return id;
    }

    private static MockHttpServletRequestBuilder cambiarLimite(long familia, UUID miembro, String limite) {
        return json(patch("/api/familias/" + familia + "/miembros/" + miembro),
                "{\"limiteMensualRecarga\": " + limite + "}");
    }

    @Test
    void swaggerEsPublico() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("familia-service"));
    }

    private ResultActions crear(UUID usuario) throws Exception {
        return pedir(json(post("/api/familias"), "{\"nombre\": \"Familia Pérez\"}"), usuario, "USUARIO");
    }

    private ResultActions agregar(long familia, UUID miembro, UUID solicitante, String rol) throws Exception {
        return pedir(json(post("/api/familias/" + familia + "/miembros"),
                "{\"cedula\": \"" + cedula(miembro) + "\", \"parentesco\": \"HIJO\", \"limiteMensualRecarga\": 30}"),
                solicitante, rol);
    }

    private long idDe(ResultActions resultado) throws Exception {
        String cuerpo = resultado.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("id").asLong();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private ResultActions pedir(MockHttpServletRequestBuilder peticion, UUID usuario, String rol) throws Exception {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("auth-service").subject(usuario.toString())
                .issuedAt(ahora).expiresAt(ahora.plusSeconds(900)).claim("roles", List.of(rol)).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return mvc.perform(peticion.header("Authorization", "Bearer " + token));
    }
}
