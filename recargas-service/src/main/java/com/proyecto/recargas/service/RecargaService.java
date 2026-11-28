package com.proyecto.recargas.service;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.exception.OperacionInvalidaException;
import com.proyecto.recargas.exception.RecursoNoEncontradoException;
import com.proyecto.recargas.feign.AcreditarRequest;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecargaService {

    private static final String APROBADA = "APROBADA";

    private final RecargaRepository recargaRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final TarjetaClient tarjetaClient;

    private final AtomicLong ultimaReferencia = new AtomicLong();

    /**
     * Sin @Transactional a propósito: no se mantiene una conexión de BD abierta durante
     * la llamada remota, y el save() del repositorio ya es transaccional.
     */
    public RecargaResponse recargar(RecargaRequest request, UUID usuarioId) {
        validarMetodoPago(request, usuarioId);

        // Pago simulado: se aprueba automáticamente.
        String referencia = generarReferencia();

        // shortcut: sin idempotencia ni estado PENDIENTE; si tarjetas-service acredita pero
        // la respuesta o el guardado fallan, hay que conciliar a mano con estos logs.
        log.info("Acreditando recarga {}: tarjeta {}, monto {}",
                referencia, request.getTarjetaId(), request.getMonto());
        tarjetaClient.acreditar(new AcreditarRequest(request.getTarjetaId(), request.getMonto()));

        Recarga recarga = Recarga.builder()
                .tarjetaId(request.getTarjetaId())
                .usuarioId(usuarioId)
                .metodoPagoId(request.getMetodoPagoId())
                .monto(request.getMonto())
                .estado(APROBADA)
                .referenciaPago(referencia)
                .build();
        try {
            return toResponse(recargaRepository.save(recarga));
        } catch (RuntimeException e) {
            log.error("Saldo acreditado pero NO registrado: recarga {}, tarjeta {}, monto {}",
                    referencia, request.getTarjetaId(), request.getMonto(), e);
            throw e;
        }
    }

    public List<RecargaResponse> listar(UUID usuarioId, boolean admin) {
        List<Recarga> recargas = admin
                ? recargaRepository.findAll()
                : recargaRepository.findByUsuarioIdOrderByFechaRecargaDesc(usuarioId);
        return recargas.stream().map(this::toResponse).toList();
    }

    public RecargaResponse obtenerPorId(UUID id, UUID usuarioId, boolean admin) {
        Recarga recarga = recargaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Recarga no encontrada: id " + id));
        if (!admin && !recarga.getUsuarioId().equals(usuarioId)) {
            throw new AccessDeniedException("La recarga no pertenece al usuario");
        }
        return toResponse(recarga);
    }

    public List<RecargaResponse> listarPorUsuario(UUID usuarioId, UUID solicitante, boolean admin) {
        if (!admin && !usuarioId.equals(solicitante)) {
            throw new AccessDeniedException("No puede consultar recargas de otro usuario");
        }
        return recargaRepository.findByUsuarioIdOrderByFechaRecargaDesc(usuarioId)
                .stream().map(this::toResponse).toList();
    }

    private void validarMetodoPago(RecargaRequest request, UUID usuarioId) {
        MetodoPago metodo = metodoPagoRepository.findById(request.getMetodoPagoId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Método de pago no encontrado: id " + request.getMetodoPagoId()));
        if (!metodo.getUsuarioId().equals(usuarioId)) {
            throw new OperacionInvalidaException("El método de pago no pertenece al usuario");
        }
        if (!Boolean.TRUE.equals(metodo.getActivo())) {
            throw new OperacionInvalidaException("El método de pago está inactivo");
        }
    }

    /** REC-{epoch millis}; avanza 1 ms si dos recargas coinciden (válido con una sola instancia). */
    private String generarReferencia() {
        long valor = ultimaReferencia.updateAndGet(
                anterior -> Math.max(anterior + 1, System.currentTimeMillis()));
        return "REC-" + valor;
    }

    private RecargaResponse toResponse(Recarga r) {
        return RecargaResponse.builder()
                .id(r.getId())
                .tarjetaId(r.getTarjetaId())
                .usuarioId(r.getUsuarioId())
                .metodoPagoId(r.getMetodoPagoId())
                .monto(r.getMonto())
                .estado(r.getEstado())
                .referenciaPago(r.getReferenciaPago())
                .fechaRecarga(r.getFechaRecarga())
                .build();
    }
}
