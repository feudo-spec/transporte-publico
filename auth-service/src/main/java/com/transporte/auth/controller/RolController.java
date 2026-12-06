package com.transporte.auth.controller;

import com.transporte.auth.dto.AsignarRolesRequest;
import com.transporte.auth.dto.RolResponse;
import com.transporte.auth.dto.RolesUsuarioResponse;
import com.transporte.auth.service.RolService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Solo con el permiso ROL_ASIGNAR (ver SecurityConfig). */
@RestController
@RequestMapping("/api/auth")
public class RolController {

    private final RolService rolService;

    public RolController(RolService rolService) {
        this.rolService = rolService;
    }

    @GetMapping("/roles")
    public List<RolResponse> listar() {
        return rolService.listar();
    }

    @GetMapping("/credenciales/roles")
    public List<RolesUsuarioResponse> rolesDe(@RequestParam List<UUID> ids) {
        return rolService.rolesDe(ids);
    }

    @PutMapping("/credenciales/{idUsuario}/roles")
    public RolesUsuarioResponse asignar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID idUsuario,
                                       @Valid @RequestBody AsignarRolesRequest request) {
        return rolService.asignar(idUsuario, request.roles(), UUID.fromString(jwt.getSubject()));
    }
}
