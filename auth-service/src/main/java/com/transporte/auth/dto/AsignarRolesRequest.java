package com.transporte.auth.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record AsignarRolesRequest(@NotEmpty(message = "debe tener al menos un rol") List<String> roles) {
}
