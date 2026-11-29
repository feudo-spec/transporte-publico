package com.proyecto.tarjetas.controller;

import com.proyecto.tarjetas.dto.AcreditarRequest;
import com.proyecto.tarjetas.dto.AcreditarResponse;
import com.proyecto.tarjetas.dto.TarjetaDuenoResponse;
import com.proyecto.tarjetas.service.TarjetaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Solo para otros servicios: exige la cabecera X-Internal-Key (ver SecurityConfig). */
@RestController
@RequestMapping("/internal/tarjetas")
@RequiredArgsConstructor
public class InternoController {

    private final TarjetaService service;

    @GetMapping("/{id}")
    public TarjetaDuenoResponse consultar(@PathVariable UUID id) {
        return service.consultarDueno(id);
    }

    @PostMapping("/acreditar")
    public AcreditarResponse acreditar(@Valid @RequestBody AcreditarRequest request) {
        return service.acreditar(request);
    }
}
