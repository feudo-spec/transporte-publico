package com.proyecto.recargas;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.proyecto.recargas.config.JwtConfig;
import com.proyecto.recargas.config.SecurityConfig;
import com.proyecto.recargas.controller.InternoController;
import com.proyecto.recargas.controller.MetodoPagoController;
import com.proyecto.recargas.controller.RecargaController;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.feign.FamiliaClient;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.feign.TarjetaDuenoResponse;
import com.proyecto.recargas.feign.TitularidadResponse;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import com.proyecto.recargas.security.ErrorSeguridadHandler;
import com.proyecto.recargas.service.MetodoPagoService;
import com.proyecto.recargas.service.ProcesadorRecargas;
import com.proyecto.recargas.service.RecargaService;
import com.proyecto.recargas.pasarela.PaypalClient;
import com.proyecto.recargas.pasarela.OrdenCreada;
import com.proyecto.recargas.feign.MiembroFamiliarResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {RecargaController.class, MetodoPagoController.class, InternoController.class}, properties = {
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

    @MockitoBean
    private RecargaRepository recargas;

    @MockitoBean
    private MetodoPagoRepository metodos;

    @MockitoBean
    private TarjetaClient tarjetas;

    @MockitoBean
    private FamiliaClient familias;

    @MockitoBean
    private PaypalClient paypal;

    @MockitoBean
    private ProcesadorRecargas procesador;


    @Test
    void sinTokenOConOtroEmisorDevuelve401() throws Exception {
        for (String ruta : List.of("/api/recargas", "/api/recargas/metodos-pago")) {
            mvc.perform(get(ruta))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
            mvc.perform(get(ruta).header("Authorization", token("otro", ANA, "USUARIO")))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void recargarTarjetaAjenaDevuelve403ConElFormatoDelContrato() throws Exception {
        Long tarjeta = 42L;
        when(tarjetas.obtener(tarjeta)).thenReturn(new TarjetaDuenoResponse(tarjeta, UUID.randomUUID(), "ACTIVA", BigDecimal.ZERO, null));
        when(familias.titularidad(any(), any())).thenReturn(new TitularidadResponse(ANA, false, null, List.of()));

        mvc.perform(post("/api/recargas").header("Authorization", bearer(ANA, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tarjetaId\": %d, \"monto\": 5}".formatted(tarjeta)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("TARJETA_AJENA"))
                .andExpect(jsonPath("$.mensaje").exists())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.ruta").value("/api/recargas"));
        verify(tarjetas, never()).acreditar(any());

        mvc.perform(post("/api/recargas").header("Authorization", bearer(ANA, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"monto\": 5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void elValidadorNoAccede() throws Exception {
        mvc.perform(get("/api/recargas").header("Authorization", bearer(ANA, "VALIDADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void elUsuarioListaSoloLoSuyoYElAdministradorTodo() throws Exception {
        mvc.perform(get("/api/recargas").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/recargas/metodos-pago").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isOk());
        verify(recargas).findByUsuarioIdOrderByFechaSolicitudDesc(ANA);
        verify(metodos).findByUsuarioIdAndActivoTrue(ANA);
        verify(recargas, never()).findAllByOrderByFechaSolicitudDesc();
        verify(metodos, never()).findAll();

        String admin = bearer(UUID.randomUUID(), "ADMINISTRADOR");
        mvc.perform(get("/api/recargas").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/recargas/metodos-pago").header("Authorization", admin)).andExpect(status().isOk());
        verify(recargas).findAllByOrderByFechaSolicitudDesc();
        verify(metodos).findAll();
    }

    @Test
    void noSeVenDatosDeOtroUsuario() throws Exception {
        UUID id = UUID.randomUUID();
        when(recargas.findById(id)).thenReturn(Optional.of(Recarga.builder().id(id).usuarioId(ANA).build()));
        String otro = bearer(UUID.randomUUID(), "USUARIO");

        for (String ruta : List.of("/api/recargas/" + id, "/api/recargas/usuario/" + ANA,
                "/api/recargas/metodos-pago/usuario/" + ANA)) {
            mvc.perform(get(ruta).header("Authorization", otro))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
            mvc.perform(get(ruta).header("Authorization", bearer(ANA, "USUARIO")))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void elTitularVeLasRecargasDeSuDependiente() throws Exception {
        UUID titular = UUID.randomUUID();
        when(familias.titularidad(eq(titular), anyString()))
                .thenReturn(new TitularidadResponse(titular, true, 1L, List.of(ANA)));

        mvc.perform(get("/api/recargas/usuario/" + ANA).header("Authorization", bearer(titular, "USUARIO")))
                .andExpect(status().isOk());

        verify(recargas).findByUsuarioIdOrUsuarioDestinoIdOrderByFechaSolicitudDesc(ANA, ANA);
    }

    @Test
    void elDuenoEliminaSuMetodoDePagoYQuedaInactivo() throws Exception {
        Long id = 5L;
        MetodoPago metodo = MetodoPago.builder().id(id).usuarioId(ANA).tipo("VISA").tokenPasarela("vault-5")
                .activo(true).build();
        when(metodos.findById(id)).thenReturn(Optional.of(metodo));

        mvc.perform(delete("/api/recargas/metodos-pago/" + id).header("Authorization", bearer(UUID.randomUUID(), "USUARIO")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/recargas/metodos-pago/" + id).header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isNoContent());
        assertEquals(false, metodo.getActivo());
        mvc.perform(delete("/api/recargas/metodos-pago/99").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    void crearDevuelve201ConElLinkYConfirmarDevuelve202Mientras() throws Exception {
        when(tarjetas.obtener(42L)).thenReturn(new TarjetaDuenoResponse(42L, ANA, "ACTIVA", BigDecimal.ZERO, null));
        when(familias.miembro(any(), any())).thenReturn(new MiembroFamiliarResponse(false, null, null));
        when(recargas.save(any(Recarga.class))).thenAnswer(i -> i.getArgument(0));
        when(paypal.crearOrden(any(), any())).thenReturn(new OrdenCreada("ORDEN-1", "https://paypal/aprobar"));

        mvc.perform(post("/api/recargas").header("Authorization", bearer(ANA, "USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tarjetaId\": 42, \"monto\": 5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.urlAprobacion").value("https://paypal/aprobar"));

        UUID id = UUID.randomUUID();
        Recarga pendiente = Recarga.builder().id(id).usuarioId(ANA).estado("PENDIENTE").build();
        when(recargas.findById(id)).thenReturn(Optional.of(pendiente));
        // el procesador simulado no cambia nada, asi que sigue pendiente
        mvc.perform(post("/api/recargas/" + id + "/confirmar").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));

        doAnswer(i -> {
            Recarga r = i.getArgument(0);
            r.setEstado(Recarga.RECHAZADA);
            r.setMotivoRechazo("Pago rechazado por PayPal");
            return r;
        }).when(procesador).procesar(any());
        mvc.perform(post("/api/recargas/" + id + "/confirmar").header("Authorization", bearer(ANA, "USUARIO")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("PAGO_RECHAZADO"));

        mvc.perform(post("/api/recargas/" + id + "/confirmar").header("Authorization", bearer(UUID.randomUUID(), "USUARIO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void recargadoDelMesPorUsuarioParaFamilia() throws Exception {
        UUID beto = UUID.randomUUID();
        when(recargas.totalRecargadoDesde(eq(ANA), any())).thenReturn(new java.math.BigDecimal("12.50"));
        when(recargas.totalRecargadoDesde(eq(beto), any())).thenReturn(java.math.BigDecimal.ZERO);

        mvc.perform(get("/internal/recargas/recargado-mes").param("usuarios", ANA.toString(), beto.toString())
                        .header("Authorization", bearer(UUID.randomUUID(), "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].usuarioId").value(ANA.toString()))
                .andExpect(jsonPath("$[0].recargado").value(12.5))
                .andExpect(jsonPath("$[1].recargado").value(0));
        verify(recargas).totalRecargadoDesde(eq(ANA), any());

        mvc.perform(get("/internal/recargas/recargado-mes").param("usuarios", ANA.toString()))
                .andExpect(status().isUnauthorized());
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
