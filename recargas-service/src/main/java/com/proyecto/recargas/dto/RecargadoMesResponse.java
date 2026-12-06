package com.proyecto.recargas.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record RecargadoMesResponse(UUID usuarioId, BigDecimal recargado) {
}
