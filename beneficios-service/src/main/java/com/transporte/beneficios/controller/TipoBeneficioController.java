package com.transporte.beneficios.controller;

import com.transporte.beneficios.dto.TipoBeneficioRequest;
import com.transporte.beneficios.dto.TipoBeneficioResponse;
import com.transporte.beneficios.service.TipoBeneficioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/beneficios/tipos")
public class TipoBeneficioController {

    private final TipoBeneficioService tipoService;

    public TipoBeneficioController(TipoBeneficioService tipoService) {
        this.tipoService = tipoService;
    }

    @GetMapping
    public List<TipoBeneficioResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return tipoService.listar(TokenUtil.esAdmin(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TipoBeneficioResponse crear(@Valid @RequestBody TipoBeneficioRequest request) {
        return tipoService.crear(request);
    }

    @PutMapping("/{idTipoBeneficio}")
    public TipoBeneficioResponse actualizar(@PathVariable Integer idTipoBeneficio,
                                            @Valid @RequestBody TipoBeneficioRequest request) {
        return tipoService.actualizar(idTipoBeneficio, request);
    }
}
