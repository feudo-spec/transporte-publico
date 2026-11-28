package com.proyecto.tarjetas.controller;

import com.proyecto.tarjetas.dto.*;
import com.proyecto.tarjetas.service.TarjetaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tarjetas")
@RequiredArgsConstructor
public class TarjetaController {

    private final TarjetaService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TarjetaResponse crear(@Valid @RequestBody TarjetaRequest request) {
        return service.crear(request);
    }

    @GetMapping
    public List<TarjetaResponse> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public TarjetaResponse obtener(@PathVariable UUID id) {
        return service.obtenerPorId(id);
    }

    @PostMapping("/acreditar")
    public AcreditarResponse acreditar(@Valid @RequestBody AcreditarRequest request) {
        return service.acreditar(request);
    }

    @PostMapping("/{numero}/usos")
    public UsoResponse registrarUso(@PathVariable String numero,
                                    @Valid @RequestBody UsoRequest request) {
        return service.registrarUso(numero, request);
    }

    @GetMapping("/{id}/saldo")
    public SaldoResponse saldo(@PathVariable UUID id) {
        return service.consultarSaldo(id);
    }
}
