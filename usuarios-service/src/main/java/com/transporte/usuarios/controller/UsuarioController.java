package com.transporte.usuarios.controller;

import com.transporte.usuarios.dto.ActualizarPerfilRequest;
import com.transporte.usuarios.dto.PaginaResponse;
import com.transporte.usuarios.dto.PerfilResponse;
import com.transporte.usuarios.exception.ApiException;
import com.transporte.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping("/me")
    public PerfilResponse miPerfil(@AuthenticationPrincipal Jwt jwt) {
        return usuarioService.obtenerPerfil(idDelToken(jwt));
    }

    @PutMapping("/me")
    public PerfilResponse actualizarMiPerfil(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody ActualizarPerfilRequest request) {
        return usuarioService.actualizarPerfil(idDelToken(jwt), request);
    }

    @GetMapping
    public PaginaResponse<PerfilResponse> listar(@RequestParam(required = false) String cedula,
                                                 @RequestParam(required = false) String estado,
                                                 @RequestParam(defaultValue = "0") int pagina,
                                                 @RequestParam(defaultValue = "20") int tamano) {
        return usuarioService.listar(cedula, estado, pagina, tamano);
    }

    @GetMapping("/{idUsuario}")
    public PerfilResponse obtener(@PathVariable UUID idUsuario) {
        return usuarioService.obtenerUsuario(idUsuario);
    }

    @PostMapping("/{idUsuario}/desactivar")
    public PerfilResponse desactivar(@PathVariable UUID idUsuario) {
        return usuarioService.desactivar(idUsuario);
    }

    private UUID idDelToken(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PERFIL_NO_ENCONTRADO", "No existe un perfil para este usuario");
        }
    }
}
