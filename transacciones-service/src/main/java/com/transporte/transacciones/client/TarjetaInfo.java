package com.transporte.transacciones.client;

import java.util.UUID;

public record TarjetaInfo(Long idTarjeta, UUID usuarioId, String estado) {
}
