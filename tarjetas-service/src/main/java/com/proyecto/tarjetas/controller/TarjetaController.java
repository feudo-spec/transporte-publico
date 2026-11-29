package com.proyecto.tarjetas.controller;

import com.proyecto.tarjetas.dto.*;
import com.proyecto.tarjetas.service.TarjetaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** El usuario sale siempre del claim sub del token, nunca de la petición. */
@RestController
@RequestMapping("/api/tarjetas")
@RequiredArgsConstructor
public class TarjetaController {

    private final TarjetaService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TarjetaResponse crear(@Valid @RequestBody TarjetaRequest request, JwtAuthenticationToken token) {
        return service.crear(request, usuario(token));
    }

    @GetMapping
    public List<TarjetaResponse> listar(JwtAuthenticationToken token) {
        return service.listar(usuario(token), esAdmin(token));
    }

    /** idTarjeta numérico: validación que usa beneficios-service. */
    @GetMapping("/{idTarjeta:\\d+}")
    public TarjetaValidacionResponse validar(@PathVariable Long idTarjeta, JwtAuthenticationToken token) {
        return service.validar(idTarjeta, usuario(token), esAdmin(token));
    }

    /** Cualquier valor no numérico: detalle por UUID. */
    @GetMapping("/{id:.*\\D.*}")
    public TarjetaResponse obtener(@PathVariable UUID id, JwtAuthenticationToken token) {
        return service.obtenerPorId(id, usuario(token), esAdmin(token));
    }

    @PostMapping("/{numero}/usos")
    public UsoResponse registrarUso(@PathVariable String numero,
                                    @Valid @RequestBody UsoRequest request) {
        return service.registrarUso(numero, request);
    }

    @GetMapping("/{id}/saldo")
    public SaldoResponse saldo(@PathVariable UUID id, JwtAuthenticationToken token) {
        return service.consultarSaldo(id, usuario(token), esAdmin(token));
    }

    private static UUID usuario(JwtAuthenticationToken token) {
        return UUID.fromString(token.getToken().getSubject());
    }

    private static boolean esAdmin(JwtAuthenticationToken token) {
        return token.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }
}
