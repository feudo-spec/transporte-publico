package com.proyecto.tarjetas.service;

import com.proyecto.tarjetas.dto.*;
import com.proyecto.tarjetas.entity.Tarjeta;
import com.proyecto.tarjetas.event.SaldoActualizadoDatos;
import com.proyecto.tarjetas.event.SaldoEventMapper;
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
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TarjetaService {

    private static final String ACTIVA = "ACTIVA";
    private static final String BLOQUEADA = "BLOQUEADA";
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
        
        return toResponse(repository.saveAndFlush(tarjeta));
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
    public TarjetaValidacionResponse validar(Long idTarjeta, UUID usuarioId, boolean admin) {
        Tarjeta t = verificarDueno(buscarPorIdTarjeta(idTarjeta), usuarioId, admin);
        return new TarjetaValidacionResponse(t.getIdTarjeta(), t.getUsuarioId(), t.getEstado());
    }

    @Transactional(readOnly = true)
    public TarjetaDuenoResponse consultarDueno(UUID id) {
        Tarjeta t = buscarPorId(id);
        return new TarjetaDuenoResponse(t.getId(), t.getUsuarioId(), t.getEstado());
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
        eventPublisher.publishEvent(SaldoEventMapper.recarga(t, anterior, monto, request.getReferencia()));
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
        eventPublisher.publishEvent(SaldoEventMapper.pasaje(t, anterior, new SaldoActualizadoDatos.Pasaje(
                request.getSistema(), request.getEstacionRuta(), original, descuento, aDebitar)));
        return new UsoResponse(t.getNumeroTarjeta(), original, descuento, aDebitar, t.getSaldo());
    }

    
    @Transactional
    public void aplicarDescuento(Long idTarjeta, BigDecimal porcentaje) {
        if (idTarjeta == null || porcentaje == null
                || porcentaje.signum() < 0 || porcentaje.compareTo(CIEN) > 0) {
            throw new OperacionInvalidaException("BeneficioAprobado inválido: tarjeta "
                    + idTarjeta + ", porcentaje " + porcentaje);
        }
        buscarPorIdTarjeta(idTarjeta).setPorcentajeDescuento(scale(porcentaje));
    }

    
    @Transactional
    public void quitarDescuento(Long idTarjeta) {
        if (idTarjeta == null) {
            throw new OperacionInvalidaException("BeneficioVencido sin idTarjeta");
        }
        buscarPorIdTarjeta(idTarjeta).setPorcentajeDescuento(scale(BigDecimal.ZERO));
    }

    
    @Transactional
    public void bloquearPorUsuario(UUID usuarioId) {
        List<Tarjeta> tarjetas = repository.findByUsuarioId(usuarioId);
        tarjetas.forEach(t -> t.setEstado(BLOQUEADA));
        repository.saveAll(tarjetas);
    }

    private Tarjeta buscarPorId(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new TarjetaNoEncontradaException("Tarjeta no encontrada: id " + id));
    }

    private Tarjeta buscarPorIdTarjeta(Long idTarjeta) {
        return repository.findByIdTarjeta(idTarjeta)
                .orElseThrow(() -> new TarjetaNoEncontradaException(
                        "Tarjeta no encontrada: idTarjeta " + idTarjeta));
    }

    private Tarjeta buscarVisible(UUID id, UUID usuarioId, boolean admin) {
        return verificarDueno(buscarPorId(id), usuarioId, admin);
    }

    /** Solo el dueño o un administrador pueden ver la tarjeta (403 para los demás). */
    private Tarjeta verificarDueno(Tarjeta t, UUID usuarioId, boolean admin) {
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
                .idTarjeta(t.getIdTarjeta())
                .numeroTarjeta(t.getNumeroTarjeta())
                .usuarioId(t.getUsuarioId())
                .saldo(t.getSaldo())
                .estado(t.getEstado())
                .porcentajeDescuento(t.getPorcentajeDescuento())
                .version(t.getVersion())
                .build();
    }
}
