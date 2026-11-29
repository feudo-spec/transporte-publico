package com.transporte.familia.controller;

import com.transporte.familia.dto.LimiteFamiliarResponse;
import com.transporte.familia.dto.TitularidadResponse;
import com.transporte.familia.service.FamiliaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Para otros microservicios con cualquier token válido. La Gateway no debe exponer /internal/**. */
@Tag(name = "Interno")
@RestController
@RequestMapping("/internal/familia")
public class InternoController {

    private final FamiliaService service;

    public InternoController(FamiliaService service) {
        this.service = service;
    }

    @Operation(summary = "Saber si un usuario es titular y quiénes dependen de él")
    @GetMapping("/titular/{usuarioId}")
    public TitularidadResponse titularidad(@PathVariable UUID usuarioId) {
        return service.titularidad(usuarioId);
    }

    @Operation(summary = "Límite mensual de recarga de un usuario, si es dependiente")
    @GetMapping("/miembros/{usuarioId}")
    public LimiteFamiliarResponse miembro(@PathVariable UUID usuarioId) {
        return service.limiteDe(usuarioId);
    }
}
