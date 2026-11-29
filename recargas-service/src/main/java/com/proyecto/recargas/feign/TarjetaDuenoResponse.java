package com.proyecto.recargas.feign;

import java.util.UUID;

public record TarjetaDuenoResponse(UUID tarjetaId, UUID idUsuario, String estado) {
}
