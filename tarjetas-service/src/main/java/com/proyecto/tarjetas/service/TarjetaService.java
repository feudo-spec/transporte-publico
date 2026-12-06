package com.proyecto.tarjetas.service;

import com.proyecto.tarjetas.client.FamiliaClient;
import com.proyecto.tarjetas.client.TitularidadResponse;
import com.proyecto.tarjetas.dto.*;
import com.proyecto.tarjetas.entity.Tarjeta;
import com.proyecto.tarjetas.event.SaldoActualizadoDatos;
import com.proyecto.tarjetas.event.SaldoEventMapper;
import com.proyecto.tarjetas.exception.OperacionInvalidaException;
import com.proyecto.tarjetas.exception.SaldoInsuficienteException;
import com.proyecto.tarjetas.exception.SaldoMaximoException;
import com.proyecto.tarjetas.exception.TarjetaNoEncontradaException;
import com.proyecto.tarjetas.exception.TarjetaYaVinculadaException;
import com.proyecto.tarjetas.repository.TarjetaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TarjetaService {

    private static final String ACTIVA = "ACTIVA";
    private static final String BLOQUEADA = "BLOQUEADA";
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal SALDO_MAXIMO = new BigDecimal("50.00");
    private static final ZoneId PANAMA = ZoneId.of("America/Panama");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TarjetaRepository repository;
    private final OutboxService outbox;
    private final FamiliaClient familiaClient;

    @Transactional
    public List<TarjetaResponse> emitirLote(int cantidad) {
        Set<String> numeros = new HashSet<>();
        List<Tarjeta> tarjetas = new ArrayList<>();
        while (tarjetas.size() < cantidad) {
            String numero = nuevoNumero();
            if (numeros.add(numero)) {
                tarjetas.add(nueva(numero, null, null));
            }
        }
        return repository.saveAllAndFlush(tarjetas).stream().map(this::toResponse).toList();
    }

    @Transactional
    public TarjetaResponse emitirEspecial(TarjetaEspecialRequest request) {
        LocalDate hoy = hoy();
        LocalDate vence = "ESTUDIANTE".equals(request.tipo()) ? hoy.plusYears(1) : hoy.plusYears(5);
        return toResponse(repository.saveAndFlush(nueva(nuevoNumero(), request.idUsuario(), vence)));
    }

    @Transactional
    public TarjetaResponse vincular(TarjetaRequest request, UUID usuarioId) {
        Tarjeta t = buscarPorNumero(request.getNumeroTarjeta());
        if (t.getUsuarioId() != null) {
            throw new TarjetaYaVinculadaException("La tarjeta " + t.getNumeroTarjeta() + " ya está vinculada a una cuenta");
        }
        validarOperable(t);
        t.setUsuarioId(usuarioId);
        return toResponse(repository.saveAndFlush(t));
    }

    @Transactional
    public TarjetaResponse desvincular(Long idTarjeta, UUID usuarioId, boolean admin) {
        Tarjeta t = buscarPorId(idTarjeta);
        if (!admin && !usuarioId.equals(t.getUsuarioId())) {
            throw new AccessDeniedException("La tarjeta no pertenece al usuario");
        }
        if (t.getUsuarioId() == null) {
            throw new OperacionInvalidaException("La tarjeta no está vinculada a ninguna cuenta");
        }
        if (t.getFechaVencimiento() != null) {
            throw new OperacionInvalidaException("Las tarjetas de estudiante o jubilado no se pueden desvincular");
        }
        // el descuento es del beneficio del dueño anterior, no de la tarjeta
        t.setUsuarioId(null);
        t.setPorcentajeDescuento(scale(BigDecimal.ZERO));
        return toResponse(repository.saveAndFlush(t));
    }

    @Transactional(readOnly = true)
    public List<TarjetaResponse> listar(UUID usuarioId, boolean admin) {
        List<Tarjeta> tarjetas = admin ? repository.findAll() : repository.findByUsuarioId(usuarioId);
        return tarjetas.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TarjetaResponse obtener(Long idTarjeta, UUID usuarioId, boolean admin, String token) {
        return toResponse(buscarVisible(idTarjeta, usuarioId, admin, token));
    }

    @Transactional(readOnly = true)
    public List<TarjetaResponse> listarFamilia(UUID usuarioId, String token) {
        TitularidadResponse titularidad = familiaClient.titularidad(usuarioId, token);
        if (!titularidad.esTitular() || titularidad.dependientes() == null
                || titularidad.dependientes().isEmpty()) {
            return List.of();
        }
        return repository.findByUsuarioIdIn(titularidad.dependientes()).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TarjetaDuenoResponse consultarDueno(Long idTarjeta) {
        Tarjeta t = buscarPorId(idTarjeta);
        return new TarjetaDuenoResponse(t.getIdTarjeta(), t.getUsuarioId(), t.getEstado(), t.getSaldo(),
                t.getFechaVencimiento());
    }

    @Transactional(readOnly = true)
    public SaldoResponse consultarSaldo(Long idTarjeta, UUID usuarioId, boolean admin, String token) {
        Tarjeta t = buscarVisible(idTarjeta, usuarioId, admin, token);
        return new SaldoResponse(t.getIdTarjeta(), t.getNumeroTarjeta(), t.getSaldo());
    }

    @Transactional
    public AcreditarResponse acreditar(AcreditarRequest request) {
        Tarjeta t = buscarPorId(request.getIdTarjeta());
        String clave = "RECARGA:" + request.getReferencia();
        Optional<SaldoActualizadoDatos> previa = outbox.buscarAplicada(clave);
        if (previa.isPresent()) {
            SaldoActualizadoDatos datos = previa.get();
            if (!datos.idTarjeta().equals(t.getIdTarjeta())) {
                throw new OperacionInvalidaException("La referencia " + request.getReferencia()
                        + " ya se usó para otra tarjeta");
            }
            return new AcreditarResponse(t.getIdTarjeta(), datos.saldoAnterior(), datos.monto(), datos.saldoResultante());
        }
        validarOperable(t);
        BigDecimal anterior = t.getSaldo();
        BigDecimal monto = scale(request.getMonto());
        if (anterior.add(monto).compareTo(SALDO_MAXIMO) > 0) {
            throw new SaldoMaximoException("La tarjeta no puede tener más de $" + SALDO_MAXIMO
                    + " de saldo; saldo actual $" + anterior + ", recarga $" + monto);
        }
        t.setSaldo(anterior.add(monto));
        repository.saveAndFlush(t);
        outbox.registrarSaldoActualizado(clave, SaldoEventMapper.recarga(t, anterior, monto, request.getReferencia()));
        return new AcreditarResponse(t.getIdTarjeta(), anterior, monto, t.getSaldo());
    }

    @Transactional
    public UsoResponse registrarUso(String numero, UsoRequest request) {
        Tarjeta t = buscarPorNumero(numero);
        String clave = "PASAJE:" + request.getIdOperacion();
        Optional<SaldoActualizadoDatos> previo = outbox.buscarAplicada(clave);
        if (previo.isPresent()) {
            return usoYaCobrado(t, previo.get());
        }
        validarOperable(t);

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
        repository.saveAndFlush(t);
        outbox.registrarSaldoActualizado(clave, SaldoEventMapper.pasaje(t, anterior, request.getIdOperacion(),
                new SaldoActualizadoDatos.Pasaje(request.getSistema(), request.getEstacionRuta(),
                        original, descuento, aDebitar)));
        return new UsoResponse(t.getNumeroTarjeta(), original, descuento, aDebitar, t.getSaldo());
    }

    @Transactional
    public void aplicarDescuento(Long idTarjeta, BigDecimal porcentaje) {
        if (idTarjeta == null || porcentaje == null
                || porcentaje.signum() < 0 || porcentaje.compareTo(CIEN) > 0) {
            throw new OperacionInvalidaException("BeneficioAprobado inválido: tarjeta "
                    + idTarjeta + ", porcentaje " + porcentaje);
        }
        buscarPorId(idTarjeta).setPorcentajeDescuento(scale(porcentaje));
    }

    @Transactional
    public void quitarDescuento(Long idTarjeta) {
        if (idTarjeta == null) {
            throw new OperacionInvalidaException("BeneficioVencido sin idTarjeta");
        }
        buscarPorId(idTarjeta).setPorcentajeDescuento(scale(BigDecimal.ZERO));
    }

    @Transactional
    public void bloquearPorUsuario(UUID usuarioId) {
        List<Tarjeta> tarjetas = repository.findByUsuarioId(usuarioId);
        tarjetas.forEach(t -> t.setEstado(BLOQUEADA));
        repository.saveAll(tarjetas);
    }

    private Tarjeta nueva(String numero, UUID usuarioId, LocalDate vence) {
        return Tarjeta.builder()
                .numeroTarjeta(numero)
                .usuarioId(usuarioId)
                .saldo(scale(BigDecimal.ZERO))
                .porcentajeDescuento(scale(BigDecimal.ZERO))
                .estado(ACTIVA)
                .fechaEmision(hoy())
                .fechaVencimiento(vence)
                .build();
    }

    private String nuevoNumero() {
        String numero;
        do {
            numero = String.valueOf(10_000_000 + RANDOM.nextInt(90_000_000));
        } while (repository.existsByNumeroTarjeta(numero));
        return numero;
    }

    private UsoResponse usoYaCobrado(Tarjeta t, SaldoActualizadoDatos datos) {
        if (!datos.idTarjeta().equals(t.getIdTarjeta())) {
            throw new OperacionInvalidaException("La operación " + datos.idOperacion() + " es de otra tarjeta");
        }
        SaldoActualizadoDatos.Pasaje pasaje = datos.pasaje();
        return new UsoResponse(t.getNumeroTarjeta(), pasaje.tarifaBase(), pasaje.descuentoAplicado(),
                pasaje.montoCobrado(), datos.saldoResultante());
    }

    private Tarjeta buscarPorId(Long idTarjeta) {
        return repository.findById(idTarjeta)
                .orElseThrow(() -> new TarjetaNoEncontradaException("Tarjeta no encontrada: idTarjeta " + idTarjeta));
    }

    private Tarjeta buscarVisible(Long idTarjeta, UUID usuarioId, boolean admin, String token) {
        Tarjeta t = buscarPorId(idTarjeta);
        if (admin || usuarioId.equals(t.getUsuarioId())) {
            return t;
        }
        if (t.getUsuarioId() != null && familiaClient.titularidad(usuarioId, token).esTitularDe(t.getUsuarioId())) {
            return t;
        }
        throw new AccessDeniedException("La tarjeta no pertenece al usuario");
    }

    private Tarjeta buscarPorNumero(String numero) {
        return repository.findByNumeroTarjeta(numero)
                .orElseThrow(() -> new TarjetaNoEncontradaException("Tarjeta no encontrada: " + numero));
    }

    private void validarOperable(Tarjeta t) {
        if (!ACTIVA.equals(t.getEstado())) {
            throw new OperacionInvalidaException("La tarjeta no está activa (estado: " + t.getEstado() + ")");
        }
        if (t.getFechaVencimiento() != null && hoy().isAfter(t.getFechaVencimiento())) {
            throw new OperacionInvalidaException("La tarjeta venció el " + t.getFechaVencimiento());
        }
    }

    private LocalDate hoy() {
        return LocalDate.now(PANAMA);
    }

    private BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private TarjetaResponse toResponse(Tarjeta t) {
        return TarjetaResponse.builder()
                .idTarjeta(t.getIdTarjeta())
                .numeroTarjeta(t.getNumeroTarjeta())
                .usuarioId(t.getUsuarioId())
                .saldo(t.getSaldo())
                .estado(t.getEstado())
                .porcentajeDescuento(t.getPorcentajeDescuento())
                .fechaEmision(t.getFechaEmision())
                .fechaVencimiento(t.getFechaVencimiento())
                .version(t.getVersion())
                .build();
    }
}
