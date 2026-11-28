package com.proyecto.recargas.controller;

import com.proyecto.recargas.dto.MetodoPagoRequest;
import com.proyecto.recargas.dto.MetodoPagoResponse;
import com.proyecto.recargas.service.MetodoPagoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/metodos-pago")
@RequiredArgsConstructor
public class MetodoPagoController {

    private final MetodoPagoService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MetodoPagoResponse crear(@Valid @RequestBody MetodoPagoRequest request) {
        return service.crear(request);
    }

    @GetMapping
    public List<MetodoPagoResponse> listar() {
        return service.listar();
    }

    @GetMapping("/usuario/{usuarioId}")
    public List<MetodoPagoResponse> listarPorUsuario(@PathVariable UUID usuarioId) {
        return service.listarPorUsuario(usuarioId);
    }
}
