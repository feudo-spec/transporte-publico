package com.proyecto.recargas.service;

import com.proyecto.recargas.feign.TitularidadResponse;
import com.proyecto.recargas.exception.TarjetaAjenaException;
import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.exception.LimiteMensualException;
import com.proyecto.recargas.exception.OperacionInvalidaException;
import com.proyecto.recargas.exception.ServicioNoDisponibleException;
import com.proyecto.recargas.feign.AcreditarRequest;
import com.proyecto.recargas.feign.FamiliaClient;
import com.proyecto.recargas.feign.MiembroFamiliarResponse;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.feign.TarjetaDuenoResponse;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RecargaServiceTest {

    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID METODO = UUID.randomUUID();
    private static final Long TARJETA = 42L;
    private static final UUID DUENO = UUID.randomUUID();
    private static final String TOKEN = "Bearer abc";

    private final RecargaRepository recargas = mock(RecargaRepository.class);
    private final MetodoPagoRepository metodos = mock(MetodoPagoRepository.class);
    private final TarjetaClient tarjetas = mock(TarjetaClient.class);
    private final FamiliaClient familias = mock(FamiliaClient.class);
    private final RecargaService service = new RecargaService(recargas, metodos, tarjetas, familias);

    @BeforeEach
    void setUp() {
        when(metodos.findById(METODO)).thenReturn(Optional.of(
                MetodoPago.builder().id(METODO).usuarioId(USUARIO).tipo("VISA").activo(true).build()));
        when(recargas.save(any(Recarga.class))).thenAnswer(i -> i.getArgument(0));
        when(tarjetas.obtener(TARJETA)).thenReturn(new TarjetaDuenoResponse(TARJETA, DUENO, "ACTIVA"));
        when(familias.miembro(DUENO, TOKEN)).thenReturn(new MiembroFamiliarResponse(false, null, null));
        when(familias.titularidad(USUARIO, TOKEN))
                .thenReturn(new TitularidadResponse(USUARIO, true, 1L, List.of(DUENO)));
    }

    @Test
    void recargarUnaTarjetaPropiaNoConsultaLaCuentaFamiliar() {
        when(tarjetas.obtener(TARJETA)).thenReturn(new TarjetaDuenoResponse(TARJETA, USUARIO, "ACTIVA"));
        when(familias.miembro(USUARIO, TOKEN)).thenReturn(new MiembroFamiliarResponse(false, null, null));

        service.recargar(request(), USUARIO, TOKEN);

        verify(familias, never()).titularidad(any(), any());
        verify(tarjetas).acreditar(any(AcreditarRequest.class));
    }

    @Test
    void noRecargaTarjetasDeOtrosUsuarios() {
        when(familias.titularidad(USUARIO, TOKEN))
                .thenReturn(new TitularidadResponse(USUARIO, false, null, List.of()));

        assertThrows(TarjetaAjenaException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verify(tarjetas, never()).acreditar(any());
        verifyNoInteractions(recargas);
    }

    @Test
    void siNoSePuedeVerificarLaFamiliaNoRecarga() {
        when(familias.titularidad(USUARIO, TOKEN)).thenThrow(mock(FeignException.class));

        assertThrows(ServicioNoDisponibleException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verify(tarjetas, never()).acreditar(any());
    }

    @Test
    void acreditaYGuardaLaRecargaAprobada() {
        RecargaResponse primera = service.recargar(request(), USUARIO, TOKEN);
        RecargaResponse segunda = service.recargar(request(), USUARIO, TOKEN);

        assertEquals(USUARIO, primera.getUsuarioId());

        assertEquals("APROBADA", primera.getEstado());
        assertTrue(primera.getReferenciaPago().matches("REC-\\d+"));
        assertNotEquals(primera.getReferenciaPago(), segunda.getReferenciaPago());
        for (RecargaResponse recarga : List.of(primera, segunda)) {
            verify(tarjetas).acreditar(
                    new AcreditarRequest(TARJETA, new BigDecimal("5.00"), recarga.getReferenciaPago()));
        }
    }

    @Test
    void rechazaMetodoDeOtroUsuarioSinAcreditar() {
        assertThrows(OperacionInvalidaException.class,
                () -> service.recargar(request(), UUID.randomUUID(), TOKEN));
        verifyNoInteractions(tarjetas, familias, recargas);
    }

    @Test
    void noGuardaSiFallaLaAcreditacion() {
        when(tarjetas.acreditar(any())).thenThrow(new IllegalStateException("caído"));

        assertThrows(IllegalStateException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verify(recargas, never()).save(any());
    }

    @Test
    void permiteLlegarJustoAlLimiteDelDuenoYGuardaElDestino() {
        dependienteConLimite("30.00", "25.00");

        service.recargar(request(), USUARIO, TOKEN);

        ArgumentCaptor<Recarga> guardada = ArgumentCaptor.forClass(Recarga.class);
        verify(recargas).save(guardada.capture());
        assertEquals(DUENO, guardada.getValue().getUsuarioDestinoId());
        assertEquals(USUARIO, guardada.getValue().getUsuarioId());
        verify(recargas).totalRecargadoDesde(DUENO, RecargaService.inicioDelMes());
    }

    @Test
    void rechazaSinAcreditarSiSuperaElLimiteMensual() {
        dependienteConLimite("30.00", "25.01");

        assertThrows(LimiteMensualException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verify(tarjetas, never()).acreditar(any());
        verify(recargas, never()).save(any());
    }

    @Test
    void noRecargaSiFamiliaNoResponde() {
        when(familias.miembro(DUENO, TOKEN)).thenThrow(mock(FeignException.class));

        assertThrows(ServicioNoDisponibleException.class, () -> service.recargar(request(), USUARIO, TOKEN));
        verify(tarjetas, never()).acreditar(any());
        verifyNoInteractions(recargas);
    }

    private void dependienteConLimite(String limite, String acumulado) {
        when(familias.miembro(DUENO, TOKEN))
                .thenReturn(new MiembroFamiliarResponse(true, 1L, new BigDecimal(limite)));
        when(recargas.totalRecargadoDesde(eq(DUENO), any())).thenReturn(new BigDecimal(acumulado));
    }

    private RecargaRequest request() {
        RecargaRequest r = new RecargaRequest();
        r.setTarjetaId(TARJETA);
        r.setMetodoPagoId(METODO);
        r.setMonto(new BigDecimal("5.00"));
        return r;
    }
}
