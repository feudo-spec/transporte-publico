package com.transporte.auth.service;

import com.transporte.auth.dto.RolResponse;
import com.transporte.auth.dto.RolesUsuarioResponse;
import com.transporte.auth.entity.Credencial;
import com.transporte.auth.entity.Permiso;
import com.transporte.auth.entity.Rol;
import com.transporte.auth.exception.ApiException;
import com.transporte.auth.repository.CredencialRepository;
import com.transporte.auth.repository.RolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class RolService {

    private static final Logger log = LoggerFactory.getLogger(RolService.class);

    // VALIDADOR es del simulador (client credentials), no de una persona
    private static final Set<String> ASIGNABLES = Set.of(Rol.USUARIO, Rol.ADMINISTRADOR);

    private final CredencialRepository credencialRepository;
    private final RolRepository rolRepository;

    public RolService(CredencialRepository credencialRepository, RolRepository rolRepository) {
        this.credencialRepository = credencialRepository;
        this.rolRepository = rolRepository;
    }

    @Transactional(readOnly = true)
    public List<RolResponse> listar() {
        return rolRepository.findAll().stream()
                .sorted(Comparator.comparing(Rol::getId))
                .map(r -> new RolResponse(r.getNombre(), r.getDescripcion(),
                        r.getPermisos().stream().map(Permiso::getCodigo).sorted().toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RolesUsuarioResponse> rolesDe(List<UUID> ids) {
        return credencialRepository.findByIdUsuarioIn(ids).stream().map(this::aResponse).toList();
    }

    /** El cambio aplica en el siguiente token del usuario (al renovar o al iniciar sesión). */
    @Transactional
    public RolesUsuarioResponse asignar(UUID idUsuario, List<String> nombres, UUID idAdmin) {
        Set<String> pedidos = new HashSet<>(nombres);
        if (!ASIGNABLES.containsAll(pedidos)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION",
                    "Solo se pueden asignar los roles " + ASIGNABLES);
        }
        Credencial credencial = credencialRepository.findByIdUsuario(idUsuario)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USUARIO_NO_ENCONTRADO", "El usuario no existe"));
        if (idUsuario.equals(idAdmin) && !pedidos.contains(Rol.ADMINISTRADOR)) {
            throw new ApiException(HttpStatus.CONFLICT, "OPERACION_INVALIDA",
                    "No puedes quitarte el rol de administrador a ti mismo");
        }
        credencial.getRoles().clear();
        for (String nombre : pedidos) {
            credencial.getRoles().add(rolRepository.findByNombre(nombre)
                    .orElseThrow(() -> new IllegalStateException("Falta el rol " + nombre)));
        }
        log.info("Roles de {} cambiados a {} por {}", idUsuario, pedidos, idAdmin);
        return aResponse(credencialRepository.save(credencial));
    }

    private RolesUsuarioResponse aResponse(Credencial credencial) {
        return new RolesUsuarioResponse(credencial.getIdUsuario(),
                credencial.getRoles().stream().map(Rol::getNombre).sorted().toList());
    }
}
