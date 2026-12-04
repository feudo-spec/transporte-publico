package com.transporte.usuarios.service;

import com.transporte.usuarios.dto.ActualizarPerfilRequest;
import com.transporte.usuarios.dto.PaginaResponse;
import com.transporte.usuarios.dto.PerfilResponse;
import com.transporte.usuarios.dto.UsuarioResumenResponse;
import com.transporte.usuarios.entity.Usuario;
import com.transporte.usuarios.exception.ApiException;
import com.transporte.usuarios.messaging.EventoPublisher;
import com.transporte.usuarios.messaging.UsuarioDesactivadoDatos;
import com.transporte.usuarios.messaging.UsuarioRegistradoDatos;
import com.transporte.usuarios.repository.UsuarioRepository;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class UsuarioService {

    private static final Logger log = LoggerFactory.getLogger(UsuarioService.class);

    private static final int TAMANO_MAXIMO = 100;

    private final UsuarioRepository usuarioRepository;
    private final EventoPublisher eventoPublisher;

    public UsuarioService(UsuarioRepository usuarioRepository, EventoPublisher eventoPublisher) {
        this.usuarioRepository = usuarioRepository;
        this.eventoPublisher = eventoPublisher;
    }

    @Transactional
    public void crearPerfil(UsuarioRegistradoDatos datos) {
        if (usuarioRepository.existsById(datos.idUsuario())) {
            log.info("El perfil {} ya existe, se ignora el evento repetido", datos.idUsuario());
            return;
        }
        String cedula = datos.cedula().trim();
        String correo = datos.correo().trim().toLowerCase();
        if (usuarioRepository.existsByCedula(cedula) || usuarioRepository.existsByCorreo(correo)) {
            log.warn("No se creo el perfil {}: la cedula o el correo ya pertenecen a otro usuario", datos.idUsuario());
            throw new AmqpRejectAndDontRequeueException("Cedula o correo duplicado para " + datos.idUsuario());
        }
        usuarioRepository.save(new Usuario(datos.idUsuario(), cedula, datos.nombres().trim(),
                datos.apellidos().trim(), datos.fechaNacimiento(), correo, limpiar(datos.telefono())));
        log.info("Perfil {} creado", datos.idUsuario());
    }

    @Transactional(readOnly = true)
    public PerfilResponse obtenerPerfil(UUID idUsuario) {
        return PerfilResponse.de(buscarPerfil(idUsuario));
    }

    @Transactional
    public PerfilResponse actualizarPerfil(UUID idUsuario, ActualizarPerfilRequest request) {
        Usuario usuario = buscarPerfil(idUsuario);
        if (!usuario.estaActivo()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "USUARIO_DESACTIVADO", "La cuenta está desactivada");
        }
        usuario.actualizar(request.nombres().trim(), request.apellidos().trim(), request.fechaNacimiento(),
                limpiar(request.telefono()));
        return PerfilResponse.de(usuario);
    }

    @Transactional(readOnly = true)
    public PaginaResponse<PerfilResponse> listar(String cedula, String estado, int pagina, int tamano) {
        if (pagina < 0 || tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION",
                    "La página debe ser 0 o mayor y el tamaño debe estar entre 1 y " + TAMANO_MAXIMO);
        }
        if (estado != null && !Usuario.ACTIVO.equals(estado) && !Usuario.DESACTIVADO.equals(estado)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION", "El estado debe ser ACTIVO o DESACTIVADO");
        }

        Specification<Usuario> filtro = (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (cedula != null && !cedula.isBlank()) {
                condiciones.add(cb.equal(root.get("cedula"), cedula.trim()));
            }
            if (estado != null) {
                condiciones.add(cb.equal(root.get("estado"), estado));
            }
            return cb.and(condiciones.toArray(new Predicate[0]));
        };
        PageRequest orden = PageRequest.of(pagina, tamano, Sort.by(Sort.Direction.DESC, "fechaRegistro"));
        return PaginaResponse.de(usuarioRepository.findAll(filtro, orden), PerfilResponse::de);
    }

    @Transactional(readOnly = true)
    public PerfilResponse obtenerUsuario(UUID idUsuario) {
        return PerfilResponse.de(buscarUsuario(idUsuario));
    }

    // si no se puede publicar el evento se hace rollback y el usuario sigue activo
    @Transactional
    public PerfilResponse desactivar(UUID idUsuario) {
        Usuario usuario = buscarUsuario(idUsuario);
        if (!usuario.estaActivo()) {
            throw new ApiException(HttpStatus.CONFLICT, "USUARIO_YA_DESACTIVADO", "El usuario ya está desactivado");
        }
        usuario.desactivar();
        usuarioRepository.flush();
        eventoPublisher.publicarUsuarioDesactivado(new UsuarioDesactivadoDatos(idUsuario, Instant.now()));
        log.info("Usuario {} desactivado", idUsuario);
        return PerfilResponse.de(usuario);
    }

    @Transactional(readOnly = true)
    public UsuarioResumenResponse buscarPorCedula(String cedula) {
        return usuarioRepository.findByCedula(cedula.trim())
                .map(UsuarioResumenResponse::de)
                .orElseThrow(this::usuarioNoEncontrado);
    }

    // los ids que no existen simplemente no vienen en la respuesta
    public List<UsuarioResumenResponse> buscarPorIds(List<UUID> ids) {
        if (ids.size() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION", "Se pueden consultar hasta 100 usuarios a la vez");
        }
        return usuarioRepository.findAllById(ids).stream().map(UsuarioResumenResponse::de).toList();
    }

    private Usuario buscarPerfil(UUID idUsuario) {
        return usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PERFIL_NO_ENCONTRADO",
                        "No existe un perfil para este usuario"));
    }

    private Usuario buscarUsuario(UUID idUsuario) {
        return usuarioRepository.findById(idUsuario).orElseThrow(this::usuarioNoEncontrado);
    }

    private ApiException usuarioNoEncontrado() {
        return new ApiException(HttpStatus.NOT_FOUND, "USUARIO_NO_ENCONTRADO", "El usuario no existe");
    }

    private String limpiar(String telefono) {
        return telefono == null || telefono.isBlank() ? null : telefono.trim();
    }
}
