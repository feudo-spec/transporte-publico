package com.transporte.auth.dto;

import java.util.List;
import java.util.UUID;

public record RolesUsuarioResponse(UUID idUsuario, List<String> roles) {
}
