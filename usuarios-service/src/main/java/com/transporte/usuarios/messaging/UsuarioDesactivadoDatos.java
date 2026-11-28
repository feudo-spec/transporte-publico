package com.transporte.usuarios.messaging;

import java.time.Instant;
import java.util.UUID;

public record UsuarioDesactivadoDatos(UUID idUsuario, Instant desactivadoEn) {
}
