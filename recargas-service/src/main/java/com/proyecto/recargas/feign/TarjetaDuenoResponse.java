package com.proyecto.recargas.feign;

import java.util.UUID;

public record TarjetaDuenoResponse(Long idTarjeta, UUID idUsuario, String estado) {
}
