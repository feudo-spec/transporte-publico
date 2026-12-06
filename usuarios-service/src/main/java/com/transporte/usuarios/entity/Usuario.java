package com.transporte.usuarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "usuario")
public class Usuario {

    public static final String ACTIVO = "ACTIVO";
    public static final String DESACTIVADO = "DESACTIVADO";

    @Id
    @Column(name = "id_usuario")
    private UUID idUsuario;

    @Column(nullable = false, unique = true, length = 20)
    private String cedula;

    @Column(nullable = false, length = 80)
    private String nombres;

    @Column(nullable = false, length = 80)
    private String apellidos;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(nullable = false, unique = true, length = 120)
    private String correo;

    @Column(length = 20)
    private String telefono;

    @Column(nullable = false, length = 15)
    private String estado;

    @Column(name = "fecha_registro", nullable = false)
    private Instant fechaRegistro;

    protected Usuario() {
    }

    public Usuario(UUID idUsuario, String cedula, String nombres, String apellidos, LocalDate fechaNacimiento,
                   String correo, String telefono) {
        this.idUsuario = idUsuario;
        this.cedula = cedula;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.fechaNacimiento = fechaNacimiento;
        this.correo = correo;
        this.telefono = telefono;
        this.estado = ACTIVO;
        this.fechaRegistro = Instant.now();
    }

    public boolean estaActivo() {
        return ACTIVO.equals(estado);
    }

    public void actualizar(String nombres, String apellidos, LocalDate fechaNacimiento, String telefono) {
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.fechaNacimiento = fechaNacimiento;
        this.telefono = telefono;
    }

    public void desactivar() {
        this.estado = DESACTIVADO;
    }

    public UUID getIdUsuario() { return idUsuario; }
    public String getCedula() { return cedula; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public String getCorreo() { return correo; }
    public String getTelefono() { return telefono; }
    public String getEstado() { return estado; }
    public Instant getFechaRegistro() { return fechaRegistro; }
}
