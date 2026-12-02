package com.proyecto.recargas.service;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.exception.LimiteMensualException;
import com.proyecto.recargas.exception.OperacionInvalidaException;
import com.proyecto.recargas.exception.RecursoNoEncontradoException;
import com.proyecto.recargas.exception.ServicioNoDisponibleException;
import com.proyecto.recargas.exception.TarjetaAjenaException;
import com.proyecto.recargas.feign.AcreditarRequest;
import com.proyecto.recargas.feign.FamiliaClient;
import com.proyecto.recargas.feign.MiembroFamiliarResponse;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.feign.TitularidadResponse;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import com.proyecto.recargas.repository.RecargaRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecargaService {

    private static final String APROBADA = "APROBADA";
    /** El mes del límite familiar se cuenta en hora de Panamá. */
    private static final ZoneId PANAMA = ZoneId.of("America/Panama");

    private final RecargaRepository recargaRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final TarjetaClient tarjetaClient;
    private final FamiliaClient familiaClient;

    private final AtomicLong ultimaReferencia = new AtomicLong();
    // shortcut: bloqueo en memoria por dueño; solo protege el límite con una única instancia
    private final Map<UUID, Object> candados = new ConcurrentHashMap<>();

    /**
     * Sin @Transactional a propósito: no se mantiene una conexión de BD abierta durante
     * la llamada remota, y el save() del repositorio ya es transaccional.
     */
    public RecargaResponse recargar(RecargaRequest request, UUID usuarioId, String autorizacion) {
        validarMetodoPago(request, usuarioId);

        // el límite depende del dueño de la tarjeta, no de quien paga
        UUID destino = consultarDueno(request.getTarjetaId());
        exigirPropiaODeDependiente(destino, usuarioId, autorizacion);
        BigDecimal limite = destino == null ? null : consultarLimite(destino, autorizacion);
        if (limite == null) {
            return acreditarYGuardar(request, usuarioId, destino);
        }
        // sumar, acreditar y guardar sin que otra recarga del mismo dueño se cuele
        synchronized (candados.computeIfAbsent(destino, id -> new Object())) {
            validarLimiteMensual(destino, request.getMonto(), limite);
            return acreditarYGuardar(request, usuarioId, destino);
        }
    }

    private RecargaResponse acreditarYGuardar(RecargaRequest request, UUID usuarioId, UUID destino) {
        // Pago simulado: se aprueba automáticamente.
        String referencia = generarReferencia();

        // shortcut: sin idempotencia ni estado PENDIENTE; si tarjetas-service acredita pero
        // la respuesta o el guardado fallan, hay que conciliar a mano con estos logs.
        log.info("Acreditando recarga {}: tarjeta {}, monto {}",
                referencia, request.getTarjetaId(), request.getMonto());
        tarjetaClient.acreditar(
                new AcreditarRequest(request.getTarjetaId(), request.getMonto(), referencia));

        Recarga recarga = Recarga.builder()
                .tarjetaId(request.getTarjetaId())
                .usuarioId(usuarioId)
                .usuarioDestinoId(destino)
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

    // el titular ve las recargas que hizo su dependiente y las que se hicieron a sus tarjetas
    public List<RecargaResponse> listarPorUsuario(UUID usuarioId, UUID solicitante, boolean admin,
                                                  String autorizacion) {
        List<Recarga> recargas;
        if (admin || usuarioId.equals(solicitante)) {
            recargas = recargaRepository.findByUsuarioIdOrderByFechaRecargaDesc(usuarioId);
        } else if (esTitularDe(solicitante, usuarioId, autorizacion)) {
            recargas = recargaRepository.findByUsuarioIdOrUsuarioDestinoIdOrderByFechaRecargaDesc(usuarioId, usuarioId);
        } else {
            throw new AccessDeniedException("No puede consultar recargas de otro usuario");
        }
        return recargas.stream().map(this::toResponse).toList();
    }

    private boolean esTitularDe(UUID titular, UUID dependiente, String autorizacion) {
        try {
            TitularidadResponse titularidad = familiaClient.titularidad(titular, autorizacion);
            return titularidad != null && titularidad.esTitularDe(dependiente);
        } catch (FeignException e) {
            throw new ServicioNoDisponibleException("No se pudo verificar la cuenta familiar", e);
        }
    }

    private UUID consultarDueno(Long tarjetaId) {
        try {
            return tarjetaClient.obtener(tarjetaId).idUsuario();
        } catch (FeignException.NotFound e) {
            throw new RecursoNoEncontradoException("Tarjeta no encontrada: id " + tarjetaId);
        } catch (FeignException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo consultar la tarjeta; la recarga no se aplicó", e);
        }
    }

    private void exigirPropiaODeDependiente(UUID destino, UUID usuarioId, String autorizacion) {
        if (usuarioId.equals(destino)) {
            return;
        }
        TitularidadResponse titularidad;
        try {
            titularidad = familiaClient.titularidad(usuarioId, autorizacion);
        } catch (FeignException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo verificar la cuenta familiar; la recarga no se aplicó", e);
        }
        if (destino == null || titularidad == null || !titularidad.esTitularDe(destino)) {
            throw new TarjetaAjenaException("La tarjeta no es suya ni de un dependiente de su cuenta familiar");
        }
    }

    /** null si no hay límite. Si familia-service no responde, la recarga no se permite. */
    private BigDecimal consultarLimite(UUID usuarioId, String autorizacion) {
        try {
            MiembroFamiliarResponse miembro = familiaClient.miembro(usuarioId, autorizacion);
            return miembro.esDependiente() ? miembro.limiteMensualRecarga() : null;
        } catch (FeignException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo verificar el límite familiar; la recarga no se aplicó", e);
        }
    }

    private void validarLimiteMensual(UUID destino, BigDecimal monto, BigDecimal limite) {
        BigDecimal acumulado = recargaRepository.totalRecargadoDesde(destino, inicioDelMes());
        if (acumulado.add(monto).compareTo(limite) > 0) {
            BigDecimal disponible = limite.subtract(acumulado).max(BigDecimal.ZERO);
            throw new LimiteMensualException("Supera el límite familiar mensual de " + limite.toPlainString()
                    + ": disponible " + disponible.toPlainString());
        }
    }

    /** Primer instante del mes en Panamá, en la zona de la JVM (la de fecha_recarga). */
    static LocalDateTime inicioDelMes() {
        return LocalDateTime.ofInstant(
                YearMonth.now(PANAMA).atDay(1).atStartOfDay(PANAMA).toInstant(), ZoneId.systemDefault());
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
