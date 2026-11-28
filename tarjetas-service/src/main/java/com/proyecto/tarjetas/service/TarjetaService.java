package com.proyecto.tarjetas.service;

import com.proyecto.tarjetas.dto.*;
import com.proyecto.tarjetas.entity.Tarjeta;
import com.proyecto.tarjetas.event.SaldoActualizadoEvent;
import com.proyecto.tarjetas.exception.OperacionInvalidaException;
import com.proyecto.tarjetas.exception.SaldoInsuficienteException;
import com.proyecto.tarjetas.exception.TarjetaNoEncontradaException;
import com.proyecto.tarjetas.repository.TarjetaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TarjetaService {

    private static final String ACTIVA = "ACTIVA";
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final TarjetaRepository repository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public TarjetaResponse crear(TarjetaRequest request, UUID usuarioId) {
        if (repository.existsByNumeroTarjeta(request.getNumeroTarjeta())) {
            throw new OperacionInvalidaException(
                    "Ya existe una tarjeta con número " + request.getNumeroTarjeta());
        }
        Tarjeta tarjeta = Tarjeta.builder()
                .numeroTarjeta(request.getNumeroTarjeta())
                .usuarioId(usuarioId)
                .saldo(scale(BigDecimal.ZERO))
                .estado(ACTIVA)
                .porcentajeDescuento(scale(BigDecimal.ZERO))
                .build();
        return toResponse(repository.save(tarjeta));
    }

    @Transactional(readOnly = true)
    public List<TarjetaResponse> listar(UUID usuarioId, boolean admin) {
        List<Tarjeta> tarjetas = admin ? repository.findAll() : repository.findByUsuarioId(usuarioId);
        return tarjetas.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TarjetaResponse obtenerPorId(UUID id, UUID usuarioId, boolean admin) {
        return toResponse(buscarVisible(id, usuarioId, admin));
    }

    @Transactional(readOnly = true)
    public SaldoResponse consultarSaldo(UUID id, UUID usuarioId, boolean admin) {
        Tarjeta t = buscarVisible(id, usuarioId, admin);
        return new SaldoResponse(t.getId(), t.getNumeroTarjeta(), t.getSaldo());
    }

    @Transactional
    public AcreditarResponse acreditar(AcreditarRequest request) {
        Tarjeta t = buscarPorId(request.getTarjetaId());
        validarActiva(t);
        BigDecimal anterior = t.getSaldo();
        BigDecimal monto = scale(request.getMonto());
        t.setSaldo(anterior.add(monto));
        repository.save(t);
        publicarSaldo(t, anterior, monto, "ACREDITACION");
        return new AcreditarResponse(t.getId(), anterior, monto, t.getSaldo());
    }

    @Transactional
    public UsoResponse registrarUso(String numero, UsoRequest request) {
        Tarjeta t = buscarPorNumero(numero);
        validarActiva(t);

        BigDecimal original = scale(request.getMonto());
        BigDecimal descuento = original.multiply(t.getPorcentajeDescuento())
                .divide(CIEN, 2, RoundingMode.HALF_UP);
        BigDecimal aDebitar = original.subtract(descuento);

        if (t.getSaldo().compareTo(aDebitar) < 0) {
            throw new SaldoInsuficienteException("Saldo insuficiente: saldo "
                    + t.getSaldo() + ", requerido " + aDebitar);
        }
        BigDecimal anterior = t.getSaldo();
        t.setSaldo(anterior.subtract(aDebitar));
        repository.save(t);
        publicarSaldo(t, anterior, aDebitar, "DEBITO");
        return new UsoResponse(t.getNumeroTarjeta(), original, descuento, aDebitar, t.getSaldo());
    }

    /** Invocado al consumir BeneficioAprobado. */
    @Transactional
    public void aplicarDescuento(UUID usuarioId, BigDecimal porcentaje) {
        if (usuarioId == null || porcentaje == null
                || porcentaje.signum() < 0 || porcentaje.compareTo(CIEN) > 0) {
            throw new OperacionInvalidaException("BeneficioAprobado inválido: usuario "
                    + usuarioId + ", porcentaje " + porcentaje);
        }
        repository.findByUsuarioId(usuarioId)
                .forEach(t -> t.setPorcentajeDescuento(scale(porcentaje)));
    }

    /** Invocado al consumir BeneficioVencido. */
    @Transactional
    public void quitarDescuento(UUID usuarioId) {
        repository.findByUsuarioId(usuarioId)
                .forEach(t -> t.setPorcentajeDescuento(scale(BigDecimal.ZERO)));
    }

    private void publicarSaldo(Tarjeta t, BigDecimal anterior, BigDecimal monto, String tipo) {
        eventPublisher.publishEvent(new SaldoActualizadoEvent(t.getId(), t.getNumeroTarjeta(),
                t.getUsuarioId(), anterior, t.getSaldo(), monto, tipo, LocalDateTime.now()));
    }

    private Tarjeta buscarPorId(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new TarjetaNoEncontradaException("Tarjeta no encontrada: id " + id));
    }

    /** Solo el dueño o un administrador pueden ver la tarjeta (403 para los demás). */
    private Tarjeta buscarVisible(UUID id, UUID usuarioId, boolean admin) {
        Tarjeta t = buscarPorId(id);
        if (!admin && !usuarioId.equals(t.getUsuarioId())) {
            throw new AccessDeniedException("La tarjeta no pertenece al usuario");
        }
        return t;
    }

    private Tarjeta buscarPorNumero(String numero) {
        return repository.findByNumeroTarjeta(numero)
                .orElseThrow(() -> new TarjetaNoEncontradaException("Tarjeta no encontrada: " + numero));
    }

    private void validarActiva(Tarjeta t) {
        if (!ACTIVA.equals(t.getEstado())) {
            throw new OperacionInvalidaException("La tarjeta no está activa (estado: " + t.getEstado() + ")");
        }
    }

    private BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private TarjetaResponse toResponse(Tarjeta t) {
        return TarjetaResponse.builder()
                .id(t.getId())
                .numeroTarjeta(t.getNumeroTarjeta())
                .usuarioId(t.getUsuarioId())
                .saldo(t.getSaldo())
                .estado(t.getEstado())
                .porcentajeDescuento(t.getPorcentajeDescuento())
                .version(t.getVersion())
                .build();
    }
}
