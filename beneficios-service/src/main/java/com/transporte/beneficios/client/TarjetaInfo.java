package com.transporte.beneficios.client;

import com.fasterxml.jackson.annotation.JsonAlias;

import java.util.UUID;

public record TarjetaInfo(
        @JsonAlias("id") Long idTarjeta,
        @JsonAlias("usuarioId") UUID idUsuario,
        String estado) {
}
