package com.proyecto.recargas.service;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.exception.OperacionInvalidaException;
import com.proyecto.recargas.feign.AcreditarRequest;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RecargaServiceTest {

    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID METODO = UUID.randomUUID();
    private static final UUID TARJETA = UUID.randomUUID();

    private final RecargaRepository recargas = mock(RecargaRepository.class);
    private final MetodoPagoRepository metodos = mock(MetodoPagoRepository.class);
    private final TarjetaClient tarjetas = mock(TarjetaClient.class);
    private final RecargaService service = new RecargaService(recargas, metodos, tarjetas);

    @BeforeEach
    void setUp() {
        when(metodos.findById(METODO)).thenReturn(Optional.of(
                MetodoPago.builder().id(METODO).usuarioId(USUARIO).tipo("VISA").activo(true).build()));
        when(recargas.save(any(Recarga.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void acreditaYGuardaLaRecargaAprobada() {
        RecargaResponse primera = service.recargar(request(), USUARIO);
        RecargaResponse segunda = service.recargar(request(), USUARIO);

        assertEquals(USUARIO, primera.getUsuarioId());

        assertEquals("APROBADA", primera.getEstado());
        assertTrue(primera.getReferenciaPago().matches("REC-\\d+"));
        assertNotEquals(primera.getReferenciaPago(), segunda.getReferenciaPago());
        verify(tarjetas, times(2)).acreditar(new AcreditarRequest(TARJETA, new BigDecimal("5.00")));
    }

    @Test
    void rechazaMetodoDeOtroUsuarioSinAcreditar() {
        assertThrows(OperacionInvalidaException.class, () -> service.recargar(request(), UUID.randomUUID()));
        verifyNoInteractions(tarjetas, recargas);
    }

    @Test
    void noGuardaSiFallaLaAcreditacion() {
        when(tarjetas.acreditar(any())).thenThrow(new IllegalStateException("caído"));

        assertThrows(IllegalStateException.class, () -> service.recargar(request(), USUARIO));
        verifyNoInteractions(recargas);
    }

    private RecargaRequest request() {
        RecargaRequest r = new RecargaRequest();
        r.setTarjetaId(TARJETA);
        r.setMetodoPagoId(METODO);
        r.setMonto(new BigDecimal("5.00"));
        return r;
    }
}
