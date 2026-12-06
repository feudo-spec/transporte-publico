package com.proyecto.recargas.service;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.dto.RecargadoMesResponse;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.exception.LimiteMensualException;
import com.proyecto.recargas.exception.OperacionInvalidaException;
import com.proyecto.recargas.exception.PagoRechazadoException;
import com.proyecto.recargas.exception.RecursoNoEncontradoException;
import com.proyecto.recargas.exception.SaldoMaximoException;
import com.proyecto.recargas.exception.ServicioNoDisponibleException;
import com.proyecto.recargas.exception.TarjetaAjenaException;
import com.proyecto.recargas.feign.FamiliaClient;
import com.proyecto.recargas.feign.MiembroFamiliarResponse;
import com.proyecto.recargas.feign.TarjetaClient;
import com.proyecto.recargas.feign.TarjetaDuenoResponse;
import com.proyecto.recargas.feign.TitularidadResponse;
import com.proyecto.recargas.pasarela.OrdenCreada;
import com.proyecto.recargas.pasarela.PasarelaNoDisponibleException;
import com.proyecto.recargas.pasarela.PaypalClient;
import com.proyecto.recargas.repository.RecargaRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecargaService {

    /** El mes del límite familiar se cuenta en hora de Panamá. */
    private static final ZoneId PANAMA = ZoneId.of("America/Panama");
    private static final BigDecimal SALDO_MAXIMO = new BigDecimal("50.00");

    private final RecargaRepository recargaRepository;
    private final TarjetaClient tarjetaClient;
    private final FamiliaClient familiaClient;
    private final ProcesadorRecargas procesador;
    private final PaypalClient paypal;

    // shortcut: bloqueo en memoria por dueño; solo protege el límite con una única instancia
    private final Map<UUID, Object> candados = new ConcurrentHashMap<>();

    /**
     * Sin @Transactional a propósito: no se mantiene una conexión de BD abierta durante
     * las llamadas remotas (tarjetas, familia y PayPal), y el save() del repositorio ya es transaccional.
     */
    public RecargaResponse recargar(RecargaRequest request, UUID usuarioId, String autorizacion) {
        // el límite depende del dueño de la tarjeta, no de quien paga
        TarjetaDuenoResponse tarjeta = consultarTarjeta(request.getTarjetaId());
        UUID destino = tarjeta.idUsuario();
        exigirPropiaODeDependiente(destino, usuarioId, autorizacion);
        validarOperable(tarjeta);
        validarSaldoMaximo(tarjeta, request.getMonto());
        BigDecimal limite = destino == null ? null : consultarLimite(destino, autorizacion);

        Recarga recarga;
        if (limite == null) {
            recarga = registrar(request, usuarioId, destino);
        } else {
            // revisar el límite y guardar la pendiente sin que otra recarga del mismo dueño se cuele
            synchronized (candados.computeIfAbsent(destino, id -> new Object())) {
                validarLimiteMensual(destino, request.getMonto(), limite);
                recarga = registrar(request, usuarioId, destino);
            }
        }

        OrdenCreada orden;
        try {
            orden = paypal.crearOrden(recarga.getId(), recarga.getMonto());
        } catch (PasarelaNoDisponibleException e) {
            procesador.rechazar(recarga, "No se pudo crear el pago en PayPal");
            throw e;
        }
        recarga.setIdOrdenPasarela(orden.id());
        recargaRepository.save(recarga);
        RecargaResponse respuesta = toResponse(recarga);
        respuesta.setUrlAprobacion(orden.urlAprobacion());
        return respuesta;
    }

    // el front la llama cuando PayPal devuelve al usuario despues de aprobar el pago
    public RecargaResponse confirmar(UUID id, UUID usuarioId, boolean admin) {
        Recarga recarga = buscarPropia(id, usuarioId, admin);
        procesador.procesar(recarga);
        if (Recarga.RECHAZADA.equals(recarga.getEstado())) {
            throw new PagoRechazadoException(recarga.getMotivoRechazo());
        }
        return toResponse(recarga);
    }

    public RecargaResponse cancelar(UUID id, UUID usuarioId, boolean admin) {
        Recarga recarga = buscarPropia(id, usuarioId, admin);
        if (Recarga.APROBADA.equals(recarga.getEstado()) || recarga.getReferenciaPasarela() != null) {
            throw new OperacionInvalidaException("La recarga ya se cobró y no se puede cancelar");
        }
        if (Recarga.PENDIENTE.equals(recarga.getEstado())) {
            procesador.rechazar(recarga, "Cancelada por el usuario en PayPal");
        }
        return toResponse(recarga);
    }

    private Recarga buscarPropia(UUID id, UUID usuarioId, boolean admin) {
        Recarga recarga = recargaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Recarga no encontrada: id " + id));
        if (!admin && !recarga.getUsuarioId().equals(usuarioId)) {
            throw new AccessDeniedException("La recarga no pertenece al usuario");
        }
        return recarga;
    }

    private Recarga registrar(RecargaRequest request, UUID usuarioId, UUID destino) {
        Recarga recarga = Recarga.builder()
                .id(UUID.randomUUID())
                .tarjetaId(request.getTarjetaId())
                .usuarioId(usuarioId)
                .usuarioDestinoId(destino)
                .monto(request.getMonto())
                .estado(Recarga.PENDIENTE)
                .fechaSolicitud(LocalDateTime.now())
                .build();
        return recargaRepository.save(recarga);
    }

    public List<RecargaResponse> listar(UUID usuarioId, boolean admin) {
        List<Recarga> recargas = admin
                ? recargaRepository.findAllByOrderByFechaSolicitudDesc()
                : recargaRepository.findByUsuarioIdOrderByFechaSolicitudDesc(usuarioId);
        return recargas.stream().map(this::toResponse).toList();
    }

    public RecargaResponse obtenerPorId(UUID id, UUID usuarioId, boolean admin) {
        return toResponse(buscarPropia(id, usuarioId, admin));
    }

    // el titular ve las recargas que hizo su dependiente y las que se hicieron a sus tarjetas
    public List<RecargaResponse> listarPorUsuario(UUID usuarioId, UUID solicitante, boolean admin,
                                                  String autorizacion) {
        List<Recarga> recargas;
        if (admin || usuarioId.equals(solicitante)) {
            recargas = recargaRepository.findByUsuarioIdOrderByFechaSolicitudDesc(usuarioId);
        } else if (esTitularDe(solicitante, usuarioId, autorizacion)) {
            recargas = recargaRepository.findByUsuarioIdOrUsuarioDestinoIdOrderByFechaSolicitudDesc(usuarioId, usuarioId);
        } else {
            throw new AccessDeniedException("No puede consultar recargas de otro usuario");
        }
        return recargas.stream().map(this::toResponse).toList();
    }

    public List<RecargadoMesResponse> recargadoEnElMes(List<UUID> usuarios) {
        if (usuarios.size() > 100) {
            throw new OperacionInvalidaException("Se pueden consultar hasta 100 usuarios a la vez");
        }
        LocalDateTime desde = inicioDelMes();
        return usuarios.stream()
                .distinct()
                .map(u -> new RecargadoMesResponse(u, recargaRepository.totalRecargadoDesde(u, desde)))
                .toList();
    }

    private boolean esTitularDe(UUID titular, UUID dependiente, String autorizacion) {
        try {
            TitularidadResponse titularidad = familiaClient.titularidad(titular, autorizacion);
            return titularidad != null && titularidad.esTitularDe(dependiente);
        } catch (FeignException e) {
            throw new ServicioNoDisponibleException("No se pudo verificar la cuenta familiar", e);
        }
    }

    // se revisa antes de cobrar en PayPal; tarjetas-service lo vuelve a revisar al acreditar
    private void validarOperable(TarjetaDuenoResponse tarjeta) {
        if (!"ACTIVA".equals(tarjeta.estado())) {
            throw new OperacionInvalidaException("La tarjeta no está activa (estado: " + tarjeta.estado() + ")");
        }
        if (tarjeta.fechaVencimiento() != null && LocalDate.now(PANAMA).isAfter(tarjeta.fechaVencimiento())) {
            throw new OperacionInvalidaException("La tarjeta venció el " + tarjeta.fechaVencimiento());
        }
    }

    private void validarSaldoMaximo(TarjetaDuenoResponse tarjeta, BigDecimal monto) {
        if (tarjeta.saldo() == null) {
            return;
        }
        BigDecimal disponible = SALDO_MAXIMO.subtract(tarjeta.saldo()).max(BigDecimal.ZERO);
        if (monto.compareTo(disponible) > 0) {
            throw new SaldoMaximoException("La tarjeta no puede tener más de $" + SALDO_MAXIMO
                    + " de saldo; puedes recargar hasta $" + disponible.setScale(2, RoundingMode.DOWN));
        }
    }

    private TarjetaDuenoResponse consultarTarjeta(Long tarjetaId) {
        try {
            return tarjetaClient.obtener(tarjetaId);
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

    /** Primer instante del mes en Panamá, en la zona de la JVM (la de fecha_solicitud). */
    static LocalDateTime inicioDelMes() {
        return LocalDateTime.ofInstant(
                YearMonth.now(PANAMA).atDay(1).atStartOfDay(PANAMA).toInstant(), ZoneId.systemDefault());
    }

    private RecargaResponse toResponse(Recarga r) {
        return RecargaResponse.builder()
                .id(r.getId())
                .tarjetaId(r.getTarjetaId())
                .usuarioId(r.getUsuarioId())
                .metodoPagoId(r.getMetodoPagoId())
                .monto(r.getMonto())
                .estado(r.getEstado())
                .referenciaPasarela(r.getReferenciaPasarela())
                .motivoRechazo(r.getMotivoRechazo())
                .fechaSolicitud(r.getFechaSolicitud())
                .fechaConfirmacion(r.getFechaConfirmacion())
                .build();
    }
}
