package com.transporte.familia.client;

import java.math.BigDecimal;
import java.util.UUID;

public record RecargadoMesResponse(UUID usuarioId, BigDecimal recargado) {
}
