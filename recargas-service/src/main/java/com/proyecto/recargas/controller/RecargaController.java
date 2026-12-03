package com.proyecto.recargas.controller;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.entity.Recarga;
import com.proyecto.recargas.service.RecargaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    // queda PENDIENTE; el front manda al usuario a urlAprobacion para que apruebe el pago en PayPal
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecargaResponse recargar(@Valid @RequestBody RecargaRequest request, JwtAuthenticationToken token) {
        return service.recargar(request, usuario(token), "Bearer " + token.getToken().getTokenValue());
    }

    // 200 si quedo aprobada, 202 si sigue pendiente (no se aprobo todavia o tarjetas no respondio)
    @PostMapping("/{id}/confirmar")
    public ResponseEntity<RecargaResponse> confirmar(@PathVariable UUID id, JwtAuthenticationToken token) {
        RecargaResponse recarga = service.confirmar(id, usuario(token), esAdmin(token));
        HttpStatus status = Recarga.APROBADA.equals(recarga.getEstado()) ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(recarga);
    }

    @PostMapping("/{id}/cancelar")
    public RecargaResponse cancelar(@PathVariable UUID id, JwtAuthenticationToken token) {
        return service.cancelar(id, usuario(token), esAdmin(token));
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
