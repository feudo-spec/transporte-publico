package com.proyecto.recargas.controller;

import com.proyecto.recargas.dto.RecargadoMesResponse;
import com.proyecto.recargas.service.RecargaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// la Gateway no expone /internal; lo llama familia-service con el token del usuario
@RestController
@RequestMapping("/internal/recargas")
@RequiredArgsConstructor
public class InternoController {

    private final RecargaService service;

    // lo recargado este mes a las tarjetas de cada usuario, lo mismo que cuenta para el limite familiar
    @GetMapping("/recargado-mes")
    public List<RecargadoMesResponse> recargadoMes(@RequestParam List<UUID> usuarios) {
        return service.recargadoEnElMes(usuarios);
    }
}
