package com.transporte.usuarios.dto;

import com.transporte.usuarios.entity.Usuario;

import java.util.UUID;

public record UsuarioResumenResponse(UUID idUsuario, String cedula, String nombres, String apellidos, String estado) {

    public static UsuarioResumenResponse de(Usuario usuario) {
        return new UsuarioResumenResponse(usuario.getIdUsuario(), usuario.getCedula(), usuario.getNombres(),
                usuario.getApellidos(), usuario.getEstado());
    }
}
