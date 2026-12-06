package com.proyecto.recargas.feign;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TarjetaDuenoResponse(Long idTarjeta, UUID idUsuario, String estado, BigDecimal saldo,
                                   LocalDate fechaVencimiento) {
}
