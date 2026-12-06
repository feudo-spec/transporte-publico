package com.transporte.familia.service;

import com.transporte.familia.client.DatosMiembros;
import com.transporte.familia.client.ValidadorUsuario;
import com.transporte.familia.dto.FamiliaResponse;
import com.transporte.familia.dto.LimiteFamiliarResponse;
import com.transporte.familia.dto.MiFamiliaResponse;
import com.transporte.familia.dto.TitularidadResponse;
import com.transporte.familia.entity.Familia;
import com.transporte.familia.entity.FamiliaUsuario;
import com.transporte.familia.exception.ApiException;
import com.transporte.familia.repository.FamiliaRepository;
import com.transporte.familia.repository.FamiliaUsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class FamiliaService {

    private static final BigDecimal LIMITE_MINIMO = new BigDecimal("1.00");
    private static final BigDecimal LIMITE_MAXIMO = new BigDecimal("500.00");

    private final FamiliaRepository familias;
    private final FamiliaUsuarioRepository usuarios;

    private final ValidadorUsuario validadorUsuario;
    private final DatosMiembros datosMiembros;

    public FamiliaService(FamiliaRepository familias, FamiliaUsuarioRepository usuarios,
                          ValidadorUsuario validadorUsuario, DatosMiembros datosMiembros) {
        this.familias = familias;
        this.usuarios = usuarios;
        this.validadorUsuario = validadorUsuario;
        this.datosMiembros = datosMiembros;
    }

    /** Quien crea la familia queda como su titular. */
    @Transactional
    public FamiliaResponse crear(String nombre, UUID titularId) {
        exigirSinFamilia(titularId);
        Familia familia = familias.save(new Familia(nombre.strip(), titularId));
        FamiliaUsuario titular = usuarios.saveAndFlush(FamiliaUsuario.titular(familia.getId(), titularId));
        return FamiliaResponse.de(familia, List.of(titular));
    }

    /**
     * Solo el titular de la familia o un administrador.
     * Sin transacción propia: no se mantiene una conexión de BD abierta mientras se consulta
     * usuarios-service; el guardado ya es transaccional y las restricciones protegen los datos.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public FamiliaResponse agregarMiembro(Long familiaId, String cedula, String parentesco, BigDecimal limiteMensual,
                                          UUID solicitante, boolean admin, String autorizacion) {
        Familia familia = buscar(familiaId);
        exigirTitularOAdmin(familiaId, solicitante, admin, "Solo el titular puede agregar miembros");
        UUID usuarioId = validadorUsuario.exigirActivoPorCedula(cedula.strip(), autorizacion);
        exigirSinFamilia(usuarioId);
        usuarios.saveAndFlush(FamiliaUsuario.dependiente(familiaId, usuarioId, parentesco,
                limiteMensual.setScale(2, RoundingMode.UNNECESSARY)));
        return FamiliaResponse.de(familia, usuarios.findByFamiliaIdOrderById(familiaId));
    }

    /** Solo el titular de la familia o un administrador. */
    @Transactional
    public FamiliaResponse cambiarLimite(Long familiaId, UUID usuarioId, BigDecimal limiteMensual,
                                         UUID solicitante, boolean admin) {
        Familia familia = buscar(familiaId);
        exigirTitularOAdmin(familiaId, solicitante, admin, "Solo el titular puede cambiar límites");
        FamiliaUsuario miembro = buscarMiembro(familiaId, usuarioId);
        if (miembro.isEsTitular()) {
            throw titularNoPermitido("El titular no tiene límite mensual");
        }
        miembro.cambiarLimite(validarLimite(limiteMensual));
        return FamiliaResponse.de(familia, usuarios.findByFamiliaIdOrderById(familiaId));
    }

    /** Solo el titular de la familia o un administrador. Al titular no se le puede eliminar. */
    @Transactional
    public void eliminarMiembro(Long familiaId, UUID usuarioId, UUID solicitante, boolean admin) {
        buscar(familiaId);
        exigirTitularOAdmin(familiaId, solicitante, admin, "Solo el titular puede eliminar miembros");
        FamiliaUsuario miembro = buscarMiembro(familiaId, usuarioId);
        if (miembro.isEsTitular()) {
            throw titularNoPermitido("No se puede eliminar al titular; elimine la familia");
        }
        usuarios.delete(miembro);
    }

    /** Solo el titular de la familia o un administrador. */
    @Transactional
    public void eliminar(Long familiaId, UUID solicitante, boolean admin) {
        Familia familia = buscar(familiaId);
        exigirTitularOAdmin(familiaId, solicitante, admin, "Solo el titular puede eliminar la familia");
        // los miembros los borra la base (ON DELETE CASCADE)
        familias.delete(familia);
    }

    /** Solo un miembro de la familia o un administrador. */
    public FamiliaResponse obtener(Long familiaId, UUID solicitante, boolean admin) {
        Familia familia = buscar(familiaId);
        List<FamiliaUsuario> miembros = usuarios.findByFamiliaIdOrderById(familiaId);
        if (!admin && miembros.stream().noneMatch(m -> m.getUsuarioId().equals(solicitante))) {
            throw accesoDenegado("No pertenece a esta familia");
        }
        return FamiliaResponse.de(familia, miembros);
    }

    /** Familia de la que usuarioId es titular. Solo el propio usuario o un administrador. */
    public FamiliaResponse obtenerPorTitular(UUID usuarioId, UUID solicitante, boolean admin) {
        if (!admin && !usuarioId.equals(solicitante)) {
            throw accesoDenegado("No puede consultar la titularidad de otro usuario");
        }
        Long familiaId = usuarios.findByUsuarioIdAndRolEnGrupo(usuarioId, FamiliaUsuario.TITULAR)
                .map(FamiliaUsuario::getFamiliaId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NO_ES_TITULAR",
                        "El usuario no es titular de una familia"));
        return FamiliaResponse.de(buscar(familiaId), usuarios.findByFamiliaIdOrderById(familiaId));
    }

    // sin transaccion para no tener la conexion abierta mientras se consulta a usuarios y recargas
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public MiFamiliaResponse miFamilia(UUID usuarioId, String autorizacion) {
        return datosMiembros.completar(obtenerPorTitular(usuarioId, usuarioId, false), autorizacion);
    }

    /** Para otros microservicios: responde siempre, sea o no titular. */
    public TitularidadResponse titularidad(UUID usuarioId) {
        return usuarios.findByUsuarioIdAndRolEnGrupo(usuarioId, FamiliaUsuario.TITULAR)
                .map(titular -> new TitularidadResponse(usuarioId, true, titular.getFamiliaId(),
                        usuarios.findByFamiliaIdOrderById(titular.getFamiliaId()).stream()
                                .filter(m -> !m.isEsTitular())
                                .map(FamiliaUsuario::getUsuarioId)
                                .toList()))
                .orElseGet(() -> new TitularidadResponse(usuarioId, false, null, List.of()));
    }

    /** Para recargas-service: el titular y quien no tiene familia no son dependientes. */
    public LimiteFamiliarResponse limiteDe(UUID usuarioId) {
        return usuarios.findByUsuarioId(usuarioId)
                .filter(m -> !m.isEsTitular())
                .map(m -> new LimiteFamiliarResponse(true, m.getFamiliaId(), m.getLimiteMensualRecarga()))
                .orElseGet(() -> new LimiteFamiliarResponse(false, null, null));
    }

    private Familia buscar(Long id) {
        return familias.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "FAMILIA_NO_ENCONTRADA",
                        "La familia no existe"));
    }

    private FamiliaUsuario buscarMiembro(Long familiaId, UUID usuarioId) {
        return usuarios.findByFamiliaIdAndUsuarioId(familiaId, usuarioId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MIEMBRO_NO_ENCONTRADO",
                        "El usuario no pertenece a esta familia"));
    }

    private void exigirTitularOAdmin(Long familiaId, UUID solicitante, boolean admin, String mensaje) {
        boolean esElTitular = usuarios.findByUsuarioIdAndRolEnGrupo(solicitante, FamiliaUsuario.TITULAR)
                .filter(t -> t.getFamiliaId().equals(familiaId))
                .isPresent();
        if (!admin && !esElTitular) {
            throw accesoDenegado(mensaje);
        }
    }

    private static BigDecimal validarLimite(BigDecimal limite) {
        if (limite == null || limite.compareTo(LIMITE_MINIMO) < 0 || limite.compareTo(LIMITE_MAXIMO) > 0
                || limite.stripTrailingZeros().scale() > 2) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "LIMITE_INVALIDO",
                    "El límite mensual debe estar entre 1.00 y 500.00, con hasta 2 decimales");
        }
        return limite.setScale(2, RoundingMode.UNNECESSARY);
    }

    private ApiException titularNoPermitido(String mensaje) {
        return new ApiException(HttpStatus.CONFLICT, "OPERACION_SOBRE_TITULAR", mensaje);
    }

    private void exigirSinFamilia(UUID usuarioId) {
        if (usuarios.existsByUsuarioId(usuarioId)) {
            throw new ApiException(HttpStatus.CONFLICT, "USUARIO_YA_EN_FAMILIA",
                    "El usuario ya pertenece a una familia");
        }
    }

    private ApiException accesoDenegado(String mensaje) {
        return new ApiException(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", mensaje);
    }
}
