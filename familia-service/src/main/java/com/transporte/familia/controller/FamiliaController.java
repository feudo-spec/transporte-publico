package com.transporte.familia.controller;

import com.transporte.familia.dto.ActualizarLimiteRequest;
import com.transporte.familia.dto.AgregarMiembroRequest;
import com.transporte.familia.dto.CrearFamiliaRequest;
import com.transporte.familia.dto.FamiliaResponse;
import com.transporte.familia.dto.MiFamiliaResponse;
import com.transporte.familia.service.FamiliaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Familias")
@RestController
@RequestMapping("/api/familias")
public class FamiliaController {

    private final FamiliaService service;

    public FamiliaController(FamiliaService service) {
        this.service = service;
    }

    @Operation(summary = "Crear una familia; el usuario del token queda como titular")
    @ApiResponse(responseCode = "201", description = "Familia creada")
    @ApiResponse(responseCode = "409", description = "El usuario ya pertenece a una familia")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FamiliaResponse crear(@Valid @RequestBody CrearFamiliaRequest request, JwtAuthenticationToken token) {
        return service.crear(request.nombre(), usuario(token));
    }

    @Operation(summary = "Agregar un miembro (titular o administrador)")
    @ApiResponse(responseCode = "201", description = "Familia con el nuevo miembro")
    @ApiResponse(responseCode = "403", description = "No es el titular")
    @ApiResponse(responseCode = "404", description = "La familia no existe o no hay un usuario con esa cédula")
    @ApiResponse(responseCode = "409", description = "El usuario ya pertenece a una familia")
    @ApiResponse(responseCode = "422", description = "El usuario no está activo")
    @ApiResponse(responseCode = "503", description = "No se pudo consultar usuarios-service")
    @PostMapping("/{id}/miembros")
    @ResponseStatus(HttpStatus.CREATED)
    public FamiliaResponse agregarMiembro(@PathVariable Long id,
                                          @Valid @RequestBody AgregarMiembroRequest request,
                                          JwtAuthenticationToken token) {
        return service.agregarMiembro(id, request.cedula(), request.parentesco(), request.limiteMensualRecarga(),
                usuario(token), esAdmin(token), "Bearer " + token.getToken().getTokenValue());
    }

    @Operation(summary = "Cambiar el límite mensual de un dependiente (titular o administrador)")
    @ApiResponse(responseCode = "200", description = "Familia actualizada")
    @ApiResponse(responseCode = "403", description = "No es el titular")
    @ApiResponse(responseCode = "404", description = "La familia o el miembro no existen")
    @ApiResponse(responseCode = "409", description = "El miembro es el titular")
    @ApiResponse(responseCode = "422", description = "Límite inválido")
    @PatchMapping("/{familiaId}/miembros/{usuarioId}")
    public FamiliaResponse cambiarLimite(@PathVariable Long familiaId, @PathVariable UUID usuarioId,
                                         @RequestBody ActualizarLimiteRequest request,
                                         JwtAuthenticationToken token) {
        return service.cambiarLimite(familiaId, usuarioId, request.limiteMensualRecarga(),
                usuario(token), esAdmin(token));
    }

    @Operation(summary = "Eliminar un miembro (titular o administrador)")
    @ApiResponse(responseCode = "204", description = "Miembro eliminado")
    @ApiResponse(responseCode = "403", description = "No es el titular")
    @ApiResponse(responseCode = "404", description = "La familia o el miembro no existen")
    @ApiResponse(responseCode = "409", description = "El miembro es el titular")
    @DeleteMapping("/{familiaId}/miembros/{usuarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarMiembro(@PathVariable Long familiaId, @PathVariable UUID usuarioId,
                                JwtAuthenticationToken token) {
        service.eliminarMiembro(familiaId, usuarioId, usuario(token), esAdmin(token));
    }

    @Operation(summary = "Eliminar una familia y sus miembros (titular o administrador)")
    @ApiResponse(responseCode = "204", description = "Familia eliminada")
    @ApiResponse(responseCode = "403", description = "No es el titular")
    @ApiResponse(responseCode = "404", description = "La familia no existe")
    @DeleteMapping("/{familiaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long familiaId, JwtAuthenticationToken token) {
        service.eliminar(familiaId, usuario(token), esAdmin(token));
    }

    @Operation(summary = "Consultar una familia y sus miembros (miembro o administrador)")
    @ApiResponse(responseCode = "200", description = "Familia")
    @ApiResponse(responseCode = "403", description = "No pertenece a la familia")
    @ApiResponse(responseCode = "404", description = "La familia no existe")
    @GetMapping("/{id}")
    public FamiliaResponse obtener(@PathVariable Long id, JwtAuthenticationToken token) {
        return service.obtener(id, usuario(token), esAdmin(token));
    }

    @Operation(summary = "Familia de la que el usuario del token es titular, con nombre, cédula y recargado del mes")
    @ApiResponse(responseCode = "200", description = "Familia")
    @ApiResponse(responseCode = "404", description = "No es titular")
    @GetMapping("/mia")
    public MiFamiliaResponse mia(JwtAuthenticationToken token) {
        return service.miFamilia(usuario(token), "Bearer " + token.getToken().getTokenValue());
    }

    @Operation(summary = "Familia de la que el usuario es titular (propio usuario o administrador)")
    @ApiResponse(responseCode = "200", description = "Familia")
    @ApiResponse(responseCode = "403", description = "Es otro usuario")
    @ApiResponse(responseCode = "404", description = "No es titular")
    @GetMapping("/titular/{usuarioId}")
    public FamiliaResponse porTitular(@PathVariable UUID usuarioId, JwtAuthenticationToken token) {
        return service.obtenerPorTitular(usuarioId, usuario(token), esAdmin(token));
    }

    private static UUID usuario(JwtAuthenticationToken token) {
        return UUID.fromString(token.getToken().getSubject());
    }

    private static boolean esAdmin(JwtAuthenticationToken token) {
        return token.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }
}
