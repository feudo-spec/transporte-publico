package com.transporte.transacciones.service;

import com.transporte.transacciones.client.TarjetaInfo;
import com.transporte.transacciones.client.ValidadorTarjeta;
import com.transporte.transacciones.dto.PagoResponse;
import com.transporte.transacciones.dto.PaginaResponse;
import com.transporte.transacciones.dto.TransaccionResponse;
import com.transporte.transacciones.entity.PagoPasaje;
import com.transporte.transacciones.entity.Transaccion;
import com.transporte.transacciones.exception.ApiException;
import com.transporte.transacciones.messaging.SaldoActualizadoDatos;
import com.transporte.transacciones.repository.PagoPasajeRepository;
import com.transporte.transacciones.repository.TransaccionRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class TransaccionService {

    private static final Logger log = LoggerFactory.getLogger(TransaccionService.class);
    private static final int TAMANO_MAXIMO = 100;
    private static final Set<String> SISTEMAS = Set.of("METRO", "METROBUS");

    private final TransaccionRepository transaccionRepository;
    private final PagoPasajeRepository pagoRepository;
    private final ValidadorTarjeta validadorTarjeta;
    private final ZoneId zona;

    public TransaccionService(TransaccionRepository transaccionRepository, PagoPasajeRepository pagoRepository,
                              ValidadorTarjeta validadorTarjeta, @Value("${transacciones.zona-horaria}") String zona) {
        this.transaccionRepository = transaccionRepository;
        this.pagoRepository = pagoRepository;
        this.validadorTarjeta = validadorTarjeta;
        this.zona = ZoneId.of(zona);
    }

    // el outbox de tarjetas puede mandar el mismo evento dos veces, por eso se revisa el idOperacion
    @Transactional
    public void registrar(SaldoActualizadoDatos datos, Instant ocurridoEn) {
        if (transaccionRepository.existsByIdOperacion(datos.idOperacion())) {
            log.info("SaldoActualizado repetido, se ignora la operacion {}", datos.idOperacion());
            return;
        }
        Transaccion transaccion = new Transaccion(datos.idOperacion(), datos.idTarjeta(), datos.idUsuario(),
                datos.tipo(), datos.naturaleza(), datos.monto(), datos.saldoResultante(), datos.idReferencia(),
                ocurridoEn);
        SaldoActualizadoDatos.Pasaje pasaje = datos.pasaje();
        if (pasaje != null) {
            transaccion.agregarPago(new PagoPasaje(transaccion, pasaje.sistema(), pasaje.estacionRuta(),
                    pasaje.tarifaBase(), pasaje.descuentoAplicado(), pasaje.montoCobrado()));
        }
        transaccionRepository.save(transaccion);
    }

    @Transactional(readOnly = true)
    public PaginaResponse<TransaccionResponse> historial(Long idTarjeta, String tipo, LocalDate desde, LocalDate hasta,
                                                         int pagina, int tamano, boolean admin,
                                                         String token) {
        validarPagina(pagina, tamano);
        if (tipo != null && !Transaccion.RECARGA.equals(tipo) && !Transaccion.PASAJE.equals(tipo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION", "El tipo debe ser RECARGA o PASAJE");
        }
        Visibilidad visibilidad = visibilidad(idTarjeta, admin, token, desde, hasta);
        Specification<Transaccion> filtro = (root, query, cb) -> {
            List<Predicate> condiciones = visibilidad.condiciones(root, cb);
            if (tipo != null) {
                condiciones.add(cb.equal(root.get("tipo"), tipo));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
        PageRequest orden = PageRequest.of(pagina, tamano, Sort.by(Sort.Direction.DESC, "fechaHora", "idTransaccion"));
        return PaginaResponse.de(transaccionRepository.findAll(filtro, orden), TransaccionResponse::de);
    }

    @Transactional(readOnly = true)
    public PaginaResponse<PagoResponse> pagos(Long idTarjeta, String sistema, LocalDate desde, LocalDate hasta,
                                              int pagina, int tamano, boolean admin, String token) {
        validarPagina(pagina, tamano);
        if (sistema != null && !SISTEMAS.contains(sistema)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION", "El sistema debe ser METRO o METROBUS");
        }
        Visibilidad visibilidad = visibilidad(idTarjeta, admin, token, desde, hasta);
        Specification<PagoPasaje> filtro = (root, query, cb) -> {
            List<Predicate> condiciones = visibilidad.condiciones(root.join("transaccion"), cb);
            if (sistema != null) {
                condiciones.add(cb.equal(root.get("sistema"), sistema));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
        PageRequest orden = PageRequest.of(pagina, tamano,
                Sort.by(Sort.Direction.DESC, "transaccion.fechaHora", "idPago"));
        return PaginaResponse.de(pagoRepository.findAll(filtro, orden), PagoResponse::de);
    }

    private Visibilidad visibilidad(Long idTarjeta, boolean admin, String token, LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION", "La fecha desde no puede ser mayor que hasta");
        }
        TarjetaInfo tarjeta = validadorTarjeta.exigirVisible(idTarjeta, token);
        UUID dueno = tarjeta.usuarioId();
        Long corte = admin || dueno == null
                ? null
                : transaccionRepository.ultimoMovimientoDeOtroDueno(idTarjeta, dueno).orElse(null);
        Instant inicio = desde == null ? null : desde.atStartOfDay(zona).toInstant();
        Instant fin = hasta == null ? null : hasta.plusDays(1).atStartOfDay(zona).toInstant();
        return new Visibilidad(idTarjeta, admin, dueno, corte, inicio, fin);
    }

    // el admin ve todo; el dueno ve lo suyo y lo que hizo la tarjeta como anonima despues del dueno anterior
    private record Visibilidad(Long idTarjeta, boolean verTodo, UUID dueno, Long corte, Instant inicio, Instant fin) {

        List<Predicate> condiciones(From<?, ?> transaccion, CriteriaBuilder cb) {
            List<Predicate> condiciones = new ArrayList<>();
            Path<UUID> idUsuario = transaccion.get("idUsuario");
            Path<Instant> fecha = transaccion.get("fechaHora");
            condiciones.add(cb.equal(transaccion.get("idTarjeta"), idTarjeta));
            if (!verTodo) {
                Predicate anonimos = corte == null
                        ? cb.isNull(idUsuario)
                        : cb.and(cb.isNull(idUsuario), cb.greaterThan(transaccion.get("idTransaccion"), corte));
                condiciones.add(dueno == null ? anonimos : cb.or(cb.equal(idUsuario, dueno), anonimos));
            }
            if (inicio != null) {
                condiciones.add(cb.greaterThanOrEqualTo(fecha, inicio));
            }
            if (fin != null) {
                condiciones.add(cb.lessThan(fecha, fin));
            }
            return condiciones;
        }
    }

    private void validarPagina(int pagina, int tamano) {
        if (pagina < 0 || tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION",
                    "La página debe ser 0 o mayor y el tamaño debe estar entre 1 y " + TAMANO_MAXIMO);
        }
    }
}
