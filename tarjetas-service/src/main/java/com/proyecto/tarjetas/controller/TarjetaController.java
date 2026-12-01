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

    @PostMapping("/lotes")
    @ResponseStatus(HttpStatus.CREATED)
    public List<TarjetaResponse> emitirLote(@Valid @RequestBody LoteRequest request) {
        return service.emitirLote(request.cantidad());
    }

    @PostMapping("/especiales")
    @ResponseStatus(HttpStatus.CREATED)
    public TarjetaResponse emitirEspecial(@Valid @RequestBody TarjetaEspecialRequest request) {
        return service.emitirEspecial(request);
    }

    @PostMapping
    public TarjetaResponse vincular(@Valid @RequestBody TarjetaRequest request, JwtAuthenticationToken token) {
        return service.vincular(request, usuario(token));
    }

    @PostMapping("/{idTarjeta}/desvincular")
    public TarjetaResponse desvincular(@PathVariable Long idTarjeta, JwtAuthenticationToken token) {
        return service.desvincular(idTarjeta, usuario(token), esAdmin(token));
    }

    @GetMapping
    public List<TarjetaResponse> listar(JwtAuthenticationToken token) {
        return service.listar(usuario(token), esAdmin(token));
    }

    @GetMapping("/familia")
    public List<TarjetaResponse> listarFamilia(JwtAuthenticationToken token) {
        return service.listarFamilia(usuario(token), token.getToken().getTokenValue());
    }

    @GetMapping("/{idTarjeta}")
    public TarjetaResponse obtener(@PathVariable Long idTarjeta, JwtAuthenticationToken token) {
        return service.obtener(idTarjeta, usuario(token), esAdmin(token), token.getToken().getTokenValue());
    }

    @PostMapping("/{numero}/usos")
    public UsoResponse registrarUso(@PathVariable String numero,
                                    @Valid @RequestBody UsoRequest request) {
        return service.registrarUso(numero, request);
    }

    @GetMapping("/{idTarjeta}/saldo")
    public SaldoResponse saldo(@PathVariable Long idTarjeta, JwtAuthenticationToken token) {
        return service.consultarSaldo(idTarjeta, usuario(token), esAdmin(token), token.getToken().getTokenValue());
    }

    private static UUID usuario(JwtAuthenticationToken token) {
        return UUID.fromString(token.getToken().getSubject());
    }

    private static boolean esAdmin(JwtAuthenticationToken token) {
        return token.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }
}
