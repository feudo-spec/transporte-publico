package com.transporte.beneficios.service;

import com.transporte.beneficios.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.Set;

final class Paginas {

    private static final int TAMANO_MAXIMO = 100;

    private Paginas() {
    }

    static PageRequest crear(int pagina, int tamano, Sort orden) {
        if (pagina < 0 || tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION",
                    "La página debe ser 0 o mayor y el tamaño debe estar entre 1 y " + TAMANO_MAXIMO);
        }
        return PageRequest.of(pagina, tamano, orden);
    }

    static void validarEstado(String estado, Set<String> permitidos) {
        if (estado != null && !permitidos.contains(estado)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION",
                    "El estado debe ser uno de: " + String.join(", ", permitidos));
        }
    }
}
