package com.transporte.beneficios.service;

import com.transporte.beneficios.dto.TipoBeneficioRequest;
import com.transporte.beneficios.dto.TipoBeneficioResponse;
import com.transporte.beneficios.entity.TipoBeneficio;
import com.transporte.beneficios.exception.ApiException;
import com.transporte.beneficios.repository.TipoBeneficioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TipoBeneficioService {

    private final TipoBeneficioRepository tipoRepository;

    public TipoBeneficioService(TipoBeneficioRepository tipoRepository) {
        this.tipoRepository = tipoRepository;
    }

    @Transactional(readOnly = true)
    public List<TipoBeneficioResponse> listar(boolean incluirInactivos) {
        List<TipoBeneficio> tipos = incluirInactivos
                ? tipoRepository.findAllByOrderByNombre()
                : tipoRepository.findByActivoTrueOrderByNombre();
        return tipos.stream().map(TipoBeneficioResponse::de).toList();
    }

    @Transactional
    public TipoBeneficioResponse crear(TipoBeneficioRequest request) {
        String nombre = request.nombre().trim();
        if (tipoRepository.existsByNombreIgnoreCase(nombre)) {
            throw tipoRepetido();
        }
        TipoBeneficio tipo = new TipoBeneficio(nombre, request.porcentajeDescuento(), limpiar(request.requisitos()),
                request.vigenciaMeses().shortValue());
        return TipoBeneficioResponse.de(tipoRepository.save(tipo));
    }

    @Transactional
    public TipoBeneficioResponse actualizar(Integer idTipo, TipoBeneficioRequest request) {
        TipoBeneficio tipo = tipoRepository.findById(idTipo)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TIPO_NO_ENCONTRADO",
                        "El tipo de beneficio no existe"));
        String nombre = request.nombre().trim();
        if (tipoRepository.existsByNombreIgnoreCaseAndIdTipoBeneficioNot(nombre, idTipo)) {
            throw tipoRepetido();
        }
        boolean activo = request.activo() == null ? tipo.isActivo() : request.activo();
        tipo.actualizar(nombre, request.porcentajeDescuento(), limpiar(request.requisitos()),
                request.vigenciaMeses().shortValue(), activo);
        return TipoBeneficioResponse.de(tipo);
    }

    private ApiException tipoRepetido() {
        return new ApiException(HttpStatus.CONFLICT, "TIPO_YA_EXISTE", "Ya existe un tipo de beneficio con ese nombre");
    }

    private String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
