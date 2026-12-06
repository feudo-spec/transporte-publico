package com.transporte.usuarios.controller;

import com.transporte.usuarios.dto.UsuarioResumenResponse;
import com.transporte.usuarios.service.UsuarioService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/internal/usuarios")
public class InternoController {

    private final UsuarioService usuarioService;

    public InternoController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    // familia-service lo usa para mostrar nombre y cedula de los miembros
    @GetMapping
    public List<UsuarioResumenResponse> buscarPorIds(@RequestParam List<UUID> ids) {
        return usuarioService.buscarPorIds(ids);
    }

    @GetMapping("/cedula/{cedula}")
    public UsuarioResumenResponse buscarPorCedula(@PathVariable String cedula) {
        return usuarioService.buscarPorCedula(cedula);
    }
}
