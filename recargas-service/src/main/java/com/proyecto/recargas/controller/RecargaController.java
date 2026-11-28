package com.proyecto.recargas.controller;

import com.proyecto.recargas.dto.RecargaRequest;
import com.proyecto.recargas.dto.RecargaResponse;
import com.proyecto.recargas.service.RecargaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/recargas")
@RequiredArgsConstructor
public class RecargaController {

    private final RecargaService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecargaResponse recargar(@Valid @RequestBody RecargaRequest request) {
        return service.recargar(request);
    }

    @GetMapping
    public List<RecargaResponse> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public RecargaResponse obtener(@PathVariable UUID id) {
        return service.obtenerPorId(id);
    }

    @GetMapping("/usuario/{usuarioId}")
    public List<RecargaResponse> listarPorUsuario(@PathVariable UUID usuarioId) {
        return service.listarPorUsuario(usuarioId);
    }
}
