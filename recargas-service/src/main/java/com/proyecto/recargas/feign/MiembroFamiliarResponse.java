package com.proyecto.recargas.feign;

import java.math.BigDecimal;

public record MiembroFamiliarResponse(boolean esDependiente, Long familiaId, BigDecimal limiteMensualRecarga) {
}
