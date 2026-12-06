package com.proyecto.recargas.service;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.exception.LimiteMensualException;
import com.proyecto.recargas.exception.OperacionInvalidaException;
import com.proyecto.recargas.exception.PagoRechazadoException;
import com.proyecto.recargas.exception.ServicioNoDisponibleException;
import com.proyecto.recargas.exception.SaldoMaximoException;
import com.proyecto.recargas.exception.TarjetaAjenaException;
import com.proyecto.recargas.feign.AcreditarRequest;
import com.proyecto.recargas.feign.FamiliaClient;
import com.proyecto.recargas.feign.MiembroFamiliarResponse;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.feign.TarjetaDuenoResponse;
import com.proyecto.recargas.feign.TitularidadResponse;
import com.proyecto.recargas.pasarela.OrdenCreada;
import com.proyecto.recargas.pasarela.PasarelaNoDisponibleException;
import com.proyecto.recargas.pasarela.PaypalClient;
import com.proyecto.recargas.pasarela.ResultadoCobro;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RecargaServiceTest {

    private static final UUID USUARIO = UUID.randomUUID();
    private static final Long TARJETA = 42L;
    private static final UUID DUENO = UUID.randomUUID();
    private static final String TOKEN = "Bearer abc";
    private static final BigDecimal CINCO = new BigDecimal("5.00");
    private static final ResultadoCobro.Pagador PAGADOR = new ResultadoCobro.Pagador("PAYER-1", "ana@personal.example.com");

    private final RecargaRepository recargas = mock(RecargaRepository.class);
    private final MetodoPagoRepository metodos = mock(MetodoPagoRepository.class);
    private final TarjetaClient tarjetas = mock(TarjetaClient.class);
    private final FamiliaClient familias = mock(FamiliaClient.class);
    private final PaypalClient paypal = mock(PaypalClient.class);
    private final ProcesadorRecargas procesador = new ProcesadorRecargas(recargas, metodos, paypal, tarjetas);
    private final RecargaService service = new RecargaService(recargas, tarjetas, familias, procesador, paypal);

    @BeforeEach
    void setUp() {
        when(recargas.save(any(Recarga.class))).thenAnswer(i -> i.getArgument(0));
        when(metodos.saveAndFlush(any(MetodoPago.class))).thenAnswer(i -> {
            MetodoPago m = i.getArgument(0);
            if (m.getId() == null) {
                m.setId(9L);
            }
            return m;
        });
        when(tarjetas.obtener(TARJETA)).thenReturn(new TarjetaDuenoResponse(TARJETA, DUENO, "ACTIVA", BigDecimal.ZERO, null));
        when(familias.miembro(DUENO, TOKEN)).thenReturn(new MiembroFamiliarResponse(false, null, null));
        when(familias.titularidad(USUARIO, TOKEN))
                .thenReturn(new TitularidadResponse(USUARIO, true, 1L, List.of(DUENO)));
        when(paypal.crearOrden(any(), any())).thenReturn(new OrdenCreada("ORDEN-1", "https://paypal/aprobar"));
        when(paypal.capturar(any(), any())).thenReturn(ResultadoCobro.aprobado("CAPTURA-1", PAGADOR));
    }

    @Test
    void crearLaRecargaDevuelveElLinkDePaypalYQuedaPendiente() {
        RecargaResponse recarga = service.recargar(request(), USUARIO, TOKEN);

        assertEquals("PENDIENTE", recarga.getEstado());
        assertEquals("https://paypal/aprobar", recarga.getUrlAprobacion());
        verify(paypal).crearOrden(recarga.getId(), CINCO);
        assertEquals("ORDEN-1", ultimaGuardada().getIdOrdenPasarela());
        verify(tarjetas, never()).acreditar(any());
    }

    @Test
    void recargarUnaTarjetaPropiaNoConsultaLaCuentaFamiliar() {
        when(tarjetas.obtener(TARJETA)).thenReturn(new TarjetaDuenoResponse(TARJETA, USUARIO, "ACTIVA", BigDecimal.ZERO, null));
        when(familias.miembro(USUARIO, TOKEN)).thenReturn(new MiembroFamiliarResponse(false, null, null));

        service.recargar(request(), USUARIO, TOKEN);

        verify(familias, never()).titularidad(any(), any());
    }

    @Test
    void noRecargaTarjetasDeOtrosUsuarios() {
        when(familias.titularidad(USUARIO, TOKEN))
                .thenReturn(new TitularidadResponse(USUARIO, false, null, List.of()));

        assertThrows(TarjetaAjenaException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verifyNoInteractions(paypal, recargas);
    }

    @Test
    void noCreaElPagoSiLaTarjetaPasariaDeCincuentaDolares() {
        when(tarjetas.obtener(TARJETA))
                .thenReturn(new TarjetaDuenoResponse(TARJETA, DUENO, "ACTIVA", new BigDecimal("47.50"), null));

        SaldoMaximoException e = assertThrows(SaldoMaximoException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        assertTrue(e.getMessage().contains("2.50"));
        verifyNoInteractions(paypal, recargas);
    }

    @Test
    void noCreaElPagoParaTarjetasBloqueadasOVencidas() {
        when(tarjetas.obtener(TARJETA)).thenReturn(new TarjetaDuenoResponse(TARJETA, DUENO, "BLOQUEADA", BigDecimal.ZERO, null));
        assertThrows(OperacionInvalidaException.class, () -> service.recargar(request(), USUARIO, TOKEN));

        when(tarjetas.obtener(TARJETA)).thenReturn(new TarjetaDuenoResponse(TARJETA, DUENO, "ACTIVA", BigDecimal.ZERO,
                LocalDate.of(2020, 1, 31)));
        assertThrows(OperacionInvalidaException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verifyNoInteractions(paypal, recargas);
    }

    @Test
    void siPaypalNoRespondeAlCrearLaOrdenQuedaRechazada() {
        when(paypal.crearOrden(any(), any())).thenThrow(new PasarelaNoDisponibleException("caído"));

        assertThrows(PasarelaNoDisponibleException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        assertEquals("RECHAZADA", ultimaGuardada().getEstado());
    }

    @Test
    void alConfirmarSeCapturaSeGuardaLaCuentaPaypalYSeAcredita() {
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));

        RecargaResponse confirmada = service.confirmar(recarga.getId(), USUARIO, false);

        assertEquals("APROBADA", confirmada.getEstado());
        assertEquals("CAPTURA-1", confirmada.getReferenciaPasarela());
        assertEquals(9L, confirmada.getMetodoPagoId());
        assertNotNull(confirmada.getFechaConfirmacion());
        verify(paypal).capturar(recarga.getId(), "ORDEN-1");
        verify(tarjetas).acreditar(new AcreditarRequest(TARJETA, CINCO, recarga.getId().toString()));
        ArgumentCaptor<MetodoPago> metodo = ArgumentCaptor.forClass(MetodoPago.class);
        verify(metodos).saveAndFlush(metodo.capture());
        assertEquals("PAYPAL", metodo.getValue().getTipo());
        assertEquals("ana@personal.example.com", metodo.getValue().getAlias());
        assertEquals("PAYER-1", metodo.getValue().getTokenPasarela());
        assertEquals(USUARIO, metodo.getValue().getUsuarioId());
    }

    @Test
    void siLaCuentaPaypalYaEstabaGuardadaSeReusaYSeReactiva() {
        MetodoPago existente = MetodoPago.builder().id(3L).usuarioId(USUARIO).tipo("PAYPAL")
                .tokenPasarela("PAYER-1").activo(false).build();
        when(metodos.findByUsuarioIdAndTokenPasarela(USUARIO, "PAYER-1")).thenReturn(Optional.of(existente));
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));

        RecargaResponse confirmada = service.confirmar(recarga.getId(), USUARIO, false);

        assertEquals(3L, confirmada.getMetodoPagoId());
        assertTrue(existente.getActivo());
    }

    @Test
    void confirmarAntesDeAprobarLaDejaPendiente() {
        when(paypal.capturar(any(), any())).thenReturn(ResultadoCobro.sinAprobar());
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));

        RecargaResponse r = service.confirmar(recarga.getId(), USUARIO, false);

        assertEquals("PENDIENTE", r.getEstado());
        verify(tarjetas, never()).acreditar(any());
    }

    @Test
    void siPaypalRechazaAlCapturarQuedaRechazada() {
        when(paypal.capturar(any(), any())).thenReturn(ResultadoCobro.rechazado("Fondos insuficientes"));
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));

        PagoRechazadoException e = assertThrows(PagoRechazadoException.class,
                () -> service.confirmar(recarga.getId(), USUARIO, false));

        assertEquals("Fondos insuficientes", e.getMessage());
        assertEquals("RECHAZADA", recarga.getEstado());
        verify(tarjetas, never()).acreditar(any());
    }

    @Test
    void otroUsuarioNoPuedeConfirmar() {
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));

        assertThrows(AccessDeniedException.class, () -> service.confirmar(recarga.getId(), UUID.randomUUID(), false));
        verifyNoInteractions(paypal);
    }

    @Test
    void cancelarLaDejaRechazadaSiNoSeCobro() {
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        Recarga cobrada = pendiente("ORDEN-2", "CAPTURA-2", 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));
        when(recargas.findById(cobrada.getId())).thenReturn(Optional.of(cobrada));

        assertEquals("RECHAZADA", service.cancelar(recarga.getId(), USUARIO, false).getEstado());
        assertThrows(OperacionInvalidaException.class, () -> service.cancelar(cobrada.getId(), USUARIO, false));
    }

    @Test
    void siTarjetasNoRespondeQuedaPendientePeroCobrada() {
        FeignException caida = error(503);
        when(tarjetas.acreditar(any())).thenThrow(caida);
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));

        RecargaResponse r = service.confirmar(recarga.getId(), USUARIO, false);

        assertEquals("PENDIENTE", r.getEstado());
        assertEquals("CAPTURA-1", r.getReferenciaPasarela());
        verify(paypal, never()).reembolsar(any(), any());
    }

    @Test
    void siTarjetasRechazaLaAcreditacionSeReembolsa() {
        FeignException rechazo = error(422);
        when(tarjetas.acreditar(any())).thenThrow(rechazo);
        Recarga recarga = pendiente("ORDEN-1", null, 1);
        when(recargas.findById(recarga.getId())).thenReturn(Optional.of(recarga));

        assertThrows(PagoRechazadoException.class, () -> service.confirmar(recarga.getId(), USUARIO, false));

        verify(paypal).reembolsar(recarga.getId(), "CAPTURA-1");
        assertEquals("RECHAZADA", recarga.getEstado());
        assertTrue(recarga.getMotivoRechazo().contains("reembols"));
    }

    @Test
    void elReintentoCapturaLasAprobadasYVenceLasViejasSinAprobar() {
        Recarga cobrada = pendiente("ORDEN-1", "CAPTURA-9", 5);
        Recarga aprobadaSinVolver = pendiente("ORDEN-2", null, 5);
        Recarga vieja = pendiente("ORDEN-3", null, 60 * 4);
        when(paypal.capturar(any(), eq("ORDEN-3"))).thenReturn(ResultadoCobro.sinAprobar());
        when(recargas.findByEstadoAndFechaSolicitudBefore(eq("PENDIENTE"), any()))
                .thenReturn(List.of(cobrada, aprobadaSinVolver, vieja));

        procesador.reintentarPendientes();

        verify(paypal, never()).capturar(cobrada.getId(), "ORDEN-1");
        assertEquals("APROBADA", cobrada.getEstado());
        assertEquals("APROBADA", aprobadaSinVolver.getEstado());
        assertEquals("RECHAZADA", vieja.getEstado());
        verify(tarjetas, never()).acreditar(new AcreditarRequest(TARJETA, CINCO, vieja.getId().toString()));
    }

    @Test
    void permiteLlegarJustoAlLimiteDelDuenoYGuardaElDestino() {
        dependienteConLimite("30.00", "25.00");

        service.recargar(request(), USUARIO, TOKEN);

        Recarga guardada = ultimaGuardada();
        assertEquals(DUENO, guardada.getUsuarioDestinoId());
        assertEquals(USUARIO, guardada.getUsuarioId());
        verify(recargas).totalRecargadoDesde(DUENO, RecargaService.inicioDelMes());
    }

    @Test
    void rechazaSinCrearOrdenSiSuperaElLimiteMensual() {
        dependienteConLimite("30.00", "25.01");

        assertThrows(LimiteMensualException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verifyNoInteractions(paypal);
        verify(recargas, never()).save(any());
    }

    @Test
    void noRecargaSiFamiliaNoResponde() {
        when(familias.miembro(DUENO, TOKEN)).thenThrow(mock(FeignException.class));

        assertThrows(ServicioNoDisponibleException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verifyNoInteractions(recargas, paypal);
    }

    private Recarga pendiente(String orden, String referencia, int minutos) {
        return Recarga.builder().id(UUID.randomUUID()).tarjetaId(TARJETA).usuarioId(USUARIO)
                .monto(CINCO).estado("PENDIENTE").idOrdenPasarela(orden).referenciaPasarela(referencia)
                .fechaSolicitud(LocalDateTime.now().minusMinutes(minutos)).build();
    }

    private Recarga ultimaGuardada() {
        ArgumentCaptor<Recarga> guardada = ArgumentCaptor.forClass(Recarga.class);
        verify(recargas, atLeastOnce()).save(guardada.capture());
        return guardada.getValue();
    }

    private static FeignException error(int status) {
        FeignException e = mock(FeignException.class);
        when(e.status()).thenReturn(status);
        return e;
    }

    private void dependienteConLimite(String limite, String acumulado) {
        when(familias.miembro(DUENO, TOKEN))
                .thenReturn(new MiembroFamiliarResponse(true, 1L, new BigDecimal(limite)));
        when(recargas.totalRecargadoDesde(eq(DUENO), any())).thenReturn(new BigDecimal(acumulado));
    }

    private RecargaRequest request() {
        RecargaRequest r = new RecargaRequest();
        r.setTarjetaId(TARJETA);
        r.setMonto(CINCO);
        return r;
    }
}
