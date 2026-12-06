package com.transporte.usuarios.dto;

import com.transporte.usuarios.entity.Usuario;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record PerfilResponse(UUID idUsuario, String cedula, String nombres, String apellidos,
                             LocalDate fechaNacimiento, String correo, String telefono, String estado,
                             Instant fechaRegistro) {

    public static PerfilResponse de(Usuario usuario) {
        return new PerfilResponse(usuario.getIdUsuario(), usuario.getCedula(), usuario.getNombres(),
                usuario.getApellidos(), usuario.getFechaNacimiento(), usuario.getCorreo(), usuario.getTelefono(),
                usuario.getEstado(), usuario.getFechaRegistro());
    }
}
