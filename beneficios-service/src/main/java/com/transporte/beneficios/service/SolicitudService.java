package com.transporte.beneficios.service;

import com.transporte.beneficios.client.TarjetaClient;
import com.transporte.beneficios.client.TarjetaInfo;
import com.transporte.beneficios.dto.PaginaResponse;
import com.transporte.beneficios.dto.ResolucionRequest;
import com.transporte.beneficios.dto.SolicitudResponse;
import com.transporte.beneficios.entity.BeneficioAsignado;
import com.transporte.beneficios.entity.SolicitudBeneficio;
import com.transporte.beneficios.entity.TipoBeneficio;
import com.transporte.beneficios.exception.ApiException;
import com.transporte.beneficios.messaging.BeneficioAprobadoDatos;
import com.transporte.beneficios.messaging.EventoPublisher;
import com.transporte.beneficios.repository.BeneficioAsignadoRepository;
import com.transporte.beneficios.repository.SolicitudBeneficioRepository;
import com.transporte.beneficios.repository.TipoBeneficioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class SolicitudService {

    private static final Logger log = LoggerFactory.getLogger(SolicitudService.class);

    private final SolicitudBeneficioRepository solicitudRepository;
    private final BeneficioAsignadoRepository asignadoRepository;
    private final TipoBeneficioRepository tipoRepository;
    private final TarjetaClient tarjetaClient;
    private final DocumentoStorage documentos;
    private final EventoPublisher eventoPublisher;
    private final TransactionTemplate transaccion;
    private final Clock reloj;
    private final boolean validarTarjetas;

    public SolicitudService(SolicitudBeneficioRepository solicitudRepository,
                            BeneficioAsignadoRepository asignadoRepository, TipoBeneficioRepository tipoRepository,
                            TarjetaClient tarjetaClient, DocumentoStorage documentos, EventoPublisher eventoPublisher,
                            TransactionTemplate transaccion, Clock reloj,
                            @Value("${tarjetas.validar}") boolean validarTarjetas) {
        this.solicitudRepository = solicitudRepository;
        this.asignadoRepository = asignadoRepository;
        this.tipoRepository = tipoRepository;
        this.tarjetaClient = tarjetaClient;
        this.documentos = documentos;
        this.eventoPublisher = eventoPublisher;
        this.transaccion = transaccion;
        this.reloj = reloj;
        this.validarTarjetas = validarTarjetas;
    }

    // sin @Transactional para no tener la conexion abierta mientras se llama a tarjetas-service
    public SolicitudResponse crear(UUID idUsuario, String token, Integer idTipo, Long idTarjeta,
                                   MultipartFile documento) {
        if (idTarjeta <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION", "El id de la tarjeta no es válido");
        }
        TipoBeneficio tipo = buscarTipo(idTipo);
        if (!tipo.isActivo()) {
            throw new ApiException(HttpStatus.CONFLICT, "TIPO_INACTIVO", "El tipo de beneficio no está disponible");
        }
        if (solicitudRepository.existsByIdTarjetaAndEstado(idTarjeta, SolicitudBeneficio.PENDIENTE)) {
            throw new ApiException(HttpStatus.CONFLICT, "SOLICITUD_PENDIENTE",
                    "La tarjeta ya tiene una solicitud pendiente de revisión");
        }
        if (validarTarjetas) {
            TarjetaInfo tarjeta = tarjetaClient.obtener(idTarjeta, token);
            if (!idUsuario.equals(tarjeta.idUsuario())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "TARJETA_AJENA", "La tarjeta no pertenece al usuario");
            }
            transaccion.executeWithoutResult(estado -> revocarDeOtroDueno(idTarjeta, idUsuario));
        }
        validarSinBeneficioVigente(idTarjeta);

        String nombreArchivo = documentos.guardar(documento);
        try {
            SolicitudBeneficio guardada = transaccion.execute(estado -> solicitudRepository.save(
                    new SolicitudBeneficio(idUsuario, idTarjeta, tipo, nombreArchivo, Instant.now(reloj))));
            log.info("Solicitud {} registrada para la tarjeta {}", guardada.getIdSolicitud(), idTarjeta);
            return SolicitudResponse.de(guardada, null);
        } catch (RuntimeException ex) {
            documentos.borrar(nombreArchivo);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<SolicitudResponse> misSolicitudes(UUID idUsuario) {
        return solicitudRepository.findByIdUsuarioOrderByFechaSolicitudDesc(idUsuario).stream()
                .map(this::aResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SolicitudResponse obtener(Long idSolicitud, UUID idUsuario, boolean esAdmin) {
        return aResponse(buscarVisible(idSolicitud, idUsuario, esAdmin));
    }

    @Transactional(readOnly = true)
    public Documento documento(Long idSolicitud, UUID idUsuario, boolean esAdmin) {
        String nombre = buscarVisible(idSolicitud, idUsuario, esAdmin).getDocumentoSoporteUrl();
        return new Documento(documentos.cargar(nombre), documentos.tipoDeContenido(nombre), nombre);
    }

    @Transactional(readOnly = true)
    public PaginaResponse<SolicitudResponse> listar(String estado, int pagina, int tamano) {
        Paginas.validarEstado(estado, Set.of(SolicitudBeneficio.PENDIENTE, SolicitudBeneficio.APROBADA,
                SolicitudBeneficio.RECHAZADA));
        PageRequest orden = Paginas.crear(pagina, tamano, Sort.by(Sort.Direction.ASC, "fechaSolicitud"));
        Page<SolicitudBeneficio> resultado = estado == null
                ? solicitudRepository.findAll(orden)
                : solicitudRepository.findByEstado(estado, orden);
        return PaginaResponse.de(resultado, this::aResponse);
    }

    // si RabbitMQ falla al aprobar se hace rollback y la solicitud sigue pendiente
    @Transactional
    public SolicitudResponse resolver(Long idSolicitud, UUID idRevisor, String token, ResolucionRequest request) {
        SolicitudBeneficio solicitud = solicitudRepository.findById(idSolicitud)
                .orElseThrow(this::solicitudNoEncontrada);
        if (!solicitud.estaPendiente()) {
            throw new ApiException(HttpStatus.CONFLICT, "SOLICITUD_YA_RESUELTA", "La solicitud ya fue resuelta");
        }
        Instant ahora = Instant.now(reloj);

        if (SolicitudBeneficio.RECHAZADA.equals(request.estado())) {
            if (request.motivoRechazo() == null || request.motivoRechazo().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION", "El motivo de rechazo es obligatorio");
            }
            solicitud.rechazar(idRevisor, request.motivoRechazo().trim(), ahora);
            log.info("Solicitud {} rechazada", idSolicitud);
            return SolicitudResponse.de(solicitud, null);
        }

        if (validarTarjetas) {
            // si el solicitante desvinculo la tarjeta mientras esperaba, el descuento quedaria para el siguiente dueño
            TarjetaInfo tarjeta = tarjetaClient.obtener(solicitud.getIdTarjeta(), token);
            if (!solicitud.getIdUsuario().equals(tarjeta.idUsuario())) {
                throw new ApiException(HttpStatus.CONFLICT, "TARJETA_DESVINCULADA",
                        "La tarjeta ya no pertenece a quien hizo la solicitud; debe rechazarse");
            }
            revocarDeOtroDueno(solicitud.getIdTarjeta(), solicitud.getIdUsuario());
        }
        validarSinBeneficioVigente(solicitud.getIdTarjeta());
        solicitud.aprobar(idRevisor, ahora);
        BeneficioAsignado asignado = asignadoRepository.saveAndFlush(
                new BeneficioAsignado(solicitud, LocalDate.now(reloj)));
        eventoPublisher.publicarBeneficioAprobado(BeneficioAprobadoDatos.de(asignado));
        log.info("Solicitud {} aprobada, beneficio {} vigente hasta {}", idSolicitud, asignado.getIdAsignacion(),
                asignado.getFechaFin());
        return SolicitudResponse.de(solicitud, asignado);
    }

    // al desvincular, tarjetas-service le quita el descuento a la tarjeta; el beneficio del dueño anterior se revoca
    // aqui para que no bloquee al nuevo dueño ni le cambie el descuento cuando venza
    private void revocarDeOtroDueno(Long idTarjeta, UUID dueno) {
        for (BeneficioAsignado asignado : asignadoRepository.findByIdTarjetaAndEstado(idTarjeta, BeneficioAsignado.VIGENTE)) {
            if (!asignado.getSolicitud().getIdUsuario().equals(dueno)) {
                asignado.revocar();
                asignadoRepository.save(asignado);
                log.info("Beneficio {} revocado: la tarjeta {} cambió de dueño", asignado.getIdAsignacion(), idTarjeta);
            }
        }
    }

    private void validarSinBeneficioVigente(Long idTarjeta) {
        if (asignadoRepository.existsByIdTarjetaAndEstado(idTarjeta, BeneficioAsignado.VIGENTE)) {
            throw new ApiException(HttpStatus.CONFLICT, "BENEFICIO_VIGENTE", "La tarjeta ya tiene un beneficio vigente");
        }
    }

    // a un usuario normal no se le dice si la solicitud de otro existe
    private SolicitudBeneficio buscarVisible(Long idSolicitud, UUID idUsuario, boolean esAdmin) {
        SolicitudBeneficio solicitud = solicitudRepository.findById(idSolicitud)
                .orElseThrow(this::solicitudNoEncontrada);
        if (!esAdmin && !solicitud.getIdUsuario().equals(idUsuario)) {
            throw solicitudNoEncontrada();
        }
        return solicitud;
    }

    private SolicitudResponse aResponse(SolicitudBeneficio solicitud) {
        BeneficioAsignado asignado = SolicitudBeneficio.APROBADA.equals(solicitud.getEstado())
                ? asignadoRepository.findBySolicitudIdSolicitud(solicitud.getIdSolicitud()).orElse(null)
                : null;
        return SolicitudResponse.de(solicitud, asignado);
    }

    private TipoBeneficio buscarTipo(Integer idTipo) {
        return tipoRepository.findById(idTipo)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TIPO_NO_ENCONTRADO",
                        "El tipo de beneficio no existe"));
    }

    private ApiException solicitudNoEncontrada() {
        return new ApiException(HttpStatus.NOT_FOUND, "SOLICITUD_NO_ENCONTRADA", "La solicitud no existe");
    }

    public record Documento(Resource archivo, MediaType tipo, String nombre) {
    }
}
