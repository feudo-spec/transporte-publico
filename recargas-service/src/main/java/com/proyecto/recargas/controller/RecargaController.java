package com.proyecto.recargas.controller;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.service.RecargaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** El usuario sale siempre del claim sub del token, nunca de la petición. */
@RestController
@RequestMapping("/api/recargas")
@RequiredArgsConstructor
public class RecargaController {

    private final RecargaService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecargaResponse recargar(@Valid @RequestBody RecargaRequest request, JwtAuthenticationToken token) {
        return service.recargar(request, usuario(token), "Bearer " + token.getToken().getTokenValue());
    }

    @GetMapping
    public List<RecargaResponse> listar(JwtAuthenticationToken token) {
        return service.listar(usuario(token), esAdmin(token));
    }

    @GetMapping("/{id}")
    public RecargaResponse obtener(@PathVariable UUID id, JwtAuthenticationToken token) {
        return service.obtenerPorId(id, usuario(token), esAdmin(token));
    }

    @GetMapping("/usuario/{usuarioId}")
    public List<RecargaResponse> listarPorUsuario(@PathVariable UUID usuarioId, JwtAuthenticationToken token) {
        return service.listarPorUsuario(usuarioId, usuario(token), esAdmin(token),
                "Bearer " + token.getToken().getTokenValue());
    }

    private static UUID usuario(JwtAuthenticationToken token) {
        return UUID.fromString(token.getToken().getSubject());
    }

    private static boolean esAdmin(JwtAuthenticationToken token) {
        return token.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }
}
