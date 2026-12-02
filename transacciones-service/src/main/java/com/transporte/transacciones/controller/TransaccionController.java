package com.transporte.transacciones.controller;

import com.transporte.transacciones.dto.PagoResponse;
import com.transporte.transacciones.dto.PaginaResponse;
import com.transporte.transacciones.dto.TransaccionResponse;
import com.transporte.transacciones.service.TransaccionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/transacciones")
public class TransaccionController {

    private final TransaccionService transaccionService;

    public TransaccionController(TransaccionService transaccionService) {
        this.transaccionService = transaccionService;
    }

    @GetMapping
    public PaginaResponse<TransaccionResponse> historial(
            @RequestParam Long tarjeta,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano,
            JwtAuthenticationToken token) {
        return transaccionService.historial(tarjeta, tipo, desde, hasta, pagina, tamano,
                esAdmin(token), token.getToken().getTokenValue());
    }

    @GetMapping("/pagos")
    public PaginaResponse<PagoResponse> pagos(
            @RequestParam Long tarjeta,
            @RequestParam(required = false) String sistema,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano,
            JwtAuthenticationToken token) {
        return transaccionService.pagos(tarjeta, sistema, desde, hasta, pagina, tamano,
                esAdmin(token), token.getToken().getTokenValue());
    }

    private static boolean esAdmin(JwtAuthenticationToken token) {
        return token.getAuthorities().stream().anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }
}
