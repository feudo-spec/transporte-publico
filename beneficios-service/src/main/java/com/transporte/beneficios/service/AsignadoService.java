package com.transporte.beneficios.service;

import com.transporte.beneficios.dto.AsignadoResponse;
import com.transporte.beneficios.dto.PaginaResponse;
import com.transporte.beneficios.entity.BeneficioAsignado;
import com.transporte.beneficios.exception.ApiException;
import com.transporte.beneficios.messaging.BeneficioVencidoDatos;
import com.transporte.beneficios.messaging.EventoPublisher;
import com.transporte.beneficios.repository.BeneficioAsignadoRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AsignadoService {

    private static final Logger log = LoggerFactory.getLogger(AsignadoService.class);

    private final BeneficioAsignadoRepository asignadoRepository;
    private final EventoPublisher eventoPublisher;
    private final TransactionTemplate transaccion;
    private final Clock reloj;

    public AsignadoService(BeneficioAsignadoRepository asignadoRepository, EventoPublisher eventoPublisher,
                           TransactionTemplate transaccion, Clock reloj) {
        this.asignadoRepository = asignadoRepository;
        this.eventoPublisher = eventoPublisher;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<AsignadoResponse> mios(UUID idUsuario) {
        return asignadoRepository.findBySolicitudIdUsuarioOrderByFechaInicioDesc(idUsuario).stream()
                .map(AsignadoResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public PaginaResponse<AsignadoResponse> listar(String estado, Long idTarjeta, int pagina, int tamano) {
        Paginas.validarEstado(estado, Set.of(BeneficioAsignado.VIGENTE, BeneficioAsignado.VENCIDO,
                BeneficioAsignado.REVOCADO));
        Specification<BeneficioAsignado> filtro = (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (estado != null) {
                condiciones.add(cb.equal(root.get("estado"), estado));
            }
            if (idTarjeta != null) {
                condiciones.add(cb.equal(root.get("idTarjeta"), idTarjeta));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
        return PaginaResponse.de(asignadoRepository.findAll(filtro,
                Paginas.crear(pagina, tamano, Sort.by(Sort.Direction.DESC, "fechaInicio"))), AsignadoResponse::de);
    }

    @Transactional
    public AsignadoResponse revocar(Long idAsignacion) {
        BeneficioAsignado asignado = asignadoRepository.findById(idAsignacion)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ASIGNACION_NO_ENCONTRADA",
                        "El beneficio asignado no existe"));
        if (!asignado.estaVigente()) {
            throw new ApiException(HttpStatus.CONFLICT, "BENEFICIO_NO_VIGENTE", "El beneficio ya no está vigente");
        }
        asignado.revocar();
        asignadoRepository.flush();
        eventoPublisher.publicarBeneficioVencido(BeneficioVencidoDatos.de(asignado, LocalDate.now(reloj)));
        log.info("Beneficio {} revocado", idAsignacion);
        return AsignadoResponse.de(asignado);
    }

    // cada beneficio va en su propia transaccion: si uno falla los demas se vencen igual
    // y el que fallo se intenta otra vez en la siguiente corrida
    public int vencerExpirados() {
        LocalDate hoy = LocalDate.now(reloj);
        List<Long> expirados = asignadoRepository.findByEstadoAndFechaFinBefore(BeneficioAsignado.VIGENTE, hoy)
                .stream().map(BeneficioAsignado::getIdAsignacion).toList();
        int vencidos = 0;
        for (Long id : expirados) {
            try {
                transaccion.executeWithoutResult(estado -> {
                    BeneficioAsignado asignado = asignadoRepository.findById(id).orElseThrow();
                    asignado.vencer();
                    asignadoRepository.flush();
                    eventoPublisher.publicarBeneficioVencido(BeneficioVencidoDatos.de(asignado, hoy));
                });
                vencidos++;
            } catch (RuntimeException ex) {
                log.error("No se pudo vencer el beneficio {}", id, ex);
            }
        }
        if (!expirados.isEmpty()) {
            log.info("Beneficios vencidos: {} de {}", vencidos, expirados.size());
        }
        return vencidos;
    }
}
