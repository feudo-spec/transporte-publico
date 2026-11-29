package com.proyecto.recargas;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.proyecto.recargas.config.JwtConfig;
import com.proyecto.recargas.config.SecurityConfig;
import com.proyecto.recargas.controller.MetodoPagoController;
import com.proyecto.recargas.controller.RecargaController;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.feign.FamiliaClient;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import com.proyecto.recargas.security.ErrorSeguridadHandler;
import com.proyecto.recargas.service.MetodoPagoService;
import com.proyecto.recargas.service.RecargaService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {RecargaController.class, MetodoPagoController.class}, properties = {
        "jwt.secret=" + SeguridadTest.SECRETO,
        "internal.api-key=clave-interna-de-pruebas"})
@Import({SecurityConfig.class, JwtConfig.class, ErrorSeguridadHandler.class,
        RecargaService.class, MetodoPagoService.class})
@ImportAutoConfiguration(FeignAutoConfiguration.class)
class SeguridadTest {

    static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";

    private static final UUID ANA = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;

    @MockBean
    private RecargaRepository recargas;

    @MockBean
    private MetodoPagoRepository metodos;

    @MockBean
    private TarjetaClient tarjetas;

    @MockBean
    private FamiliaClient familias;

    @Test
    void sinTokenOConOtroEmisorDevuelve401() throws Exception {
        for (String ruta : List.of("/api/recargas", "/api/metodos-pago")) {
            mvc.perform(get(ruta))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
            mvc.perform(get(ruta).header("Authorization", token("otro", ANA, "USUARIO")))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void elValidadorNoAccede() throws Exception {
        mvc.perform(get("/api/recargas").header("Authorization", bearer(ANA, "VALIDADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void elMetodoDePagoQuedaANombreDelTokenAunqueElCuerpoDigaOtro() throws Exception {
        when(metodos.saveAndFlush(any(MetodoPago.class))).thenAnswer(i -> i.getArgument(0));
        String cuerpo = "{\"usuarioId\": \"%s\", \"tipo\": \"visa\"}".formatted(UUID.randomUUID());

        mvc.perform(post("/api/metodos-pago").header("Authorization", bearer(ANA, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated());

        ArgumentCaptor<MetodoPago> guardado = ArgumentCaptor.forClass(MetodoPago.class);
        verify(metodos).saveAndFlush(guardado.capture());
        assertEquals(ANA, guardado.getValue().getUsuarioId());
    }

    @Test
    void elUsuarioListaSoloLoSuyoYElAdministradorTodo() throws Exception {
        mvc.perform(get("/api/recargas").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/metodos-pago").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isOk());
        verify(recargas).findByUsuarioIdOrderByFechaRecargaDesc(ANA);
        verify(metodos).findByUsuarioId(ANA);
        verify(recargas, never()).findAll();
        verify(metodos, never()).findAll();

        String admin = bearer(UUID.randomUUID(), "ADMINISTRADOR");
        mvc.perform(get("/api/recargas").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/metodos-pago").header("Authorization", admin)).andExpect(status().isOk());
        verify(recargas).findAll();
        verify(metodos).findAll();
    }

    @Test
    void noSeVenDatosDeOtroUsuario() throws Exception {
        UUID id = UUID.randomUUID();
        when(recargas.findById(id)).thenReturn(Optional.of(Recarga.builder().id(id).usuarioId(ANA).build()));
        String otro = bearer(UUID.randomUUID(), "USUARIO");

        for (String ruta : List.of("/api/recargas/" + id, "/api/recargas/usuario/" + ANA,
                "/api/metodos-pago/usuario/" + ANA)) {
            mvc.perform(get(ruta).header("Authorization", otro))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
            mvc.perform(get(ruta).header("Authorization", bearer(ANA, "USUARIO")))
                    .andExpect(status().isOk());
        }
    }

    private static String bearer(UUID sub, String rol) {
        return token("auth-service", sub, rol);
    }

    private static String token(String emisor, UUID sub, String rol) {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(emisor).subject(sub.toString())
                .issuedAt(ahora).expiresAt(ahora.plusSeconds(900)).claim("roles", List.of(rol)).build();
        return "Bearer " + encoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
