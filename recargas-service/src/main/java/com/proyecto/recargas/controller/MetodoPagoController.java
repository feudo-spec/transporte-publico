package com.proyecto.recargas.controller;

import com.proyecto.recargas.dto.MetodoPagoResponse;
import com.proyecto.recargas.service.MetodoPagoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Los métodos se crean solos con la cuenta PayPal con la que el usuario paga una recarga.
 * El usuario sale siempre del claim sub del token, nunca de la petición.
 */
@RestController
@RequestMapping("/api/recargas/metodos-pago")
@RequiredArgsConstructor
public class MetodoPagoController {

    private final MetodoPagoService service;

    @GetMapping
    public List<MetodoPagoResponse> listar(JwtAuthenticationToken token) {
        return service.listar(usuario(token), esAdmin(token));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id, JwtAuthenticationToken token) {
        service.eliminar(id, usuario(token), esAdmin(token));
    }

    @GetMapping("/usuario/{usuarioId}")
    public List<MetodoPagoResponse> listarPorUsuario(@PathVariable UUID usuarioId, JwtAuthenticationToken token) {
        return service.listarPorUsuario(usuarioId, usuario(token), esAdmin(token));
    }

    private static UUID usuario(JwtAuthenticationToken token) {
        return UUID.fromString(token.getToken().getSubject());
    }

    private static boolean esAdmin(JwtAuthenticationToken token) {
        return token.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }
}
