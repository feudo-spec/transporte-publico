package com.transporte.beneficios.controller;

import com.transporte.beneficios.dto.AsignadoResponse;
import com.transporte.beneficios.dto.PaginaResponse;
import com.transporte.beneficios.service.AsignadoService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/beneficios/asignados")
public class AsignadoController {

    private final AsignadoService asignadoService;

    public AsignadoController(AsignadoService asignadoService) {
        this.asignadoService = asignadoService;
    }

    @GetMapping("/mios")
    public List<AsignadoResponse> mios(@AuthenticationPrincipal Jwt jwt) {
        return asignadoService.mios(TokenUtil.idUsuario(jwt));
    }

    @GetMapping
    public PaginaResponse<AsignadoResponse> listar(@RequestParam(required = false) String estado,
                                                   @RequestParam(required = false) Long idTarjeta,
                                                   @RequestParam(defaultValue = "0") int pagina,
                                                   @RequestParam(defaultValue = "20") int tamano) {
        return asignadoService.listar(estado, idTarjeta, pagina, tamano);
    }

    @PostMapping("/{idAsignacion}/revocar")
    public AsignadoResponse revocar(@PathVariable Long idAsignacion) {
        return asignadoService.revocar(idAsignacion);
    }
}
