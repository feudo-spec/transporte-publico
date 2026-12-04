package com.transporte.familia.client;

import com.transporte.familia.dto.FamiliaResponse;
import com.transporte.familia.dto.MiFamiliaResponse;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

// junta los datos de cada miembro que no guarda familia-service. Si usuarios o recargas no responden
// la familia se devuelve igual, solo sin esos campos
@Component
public class DatosMiembros {

    private static final Logger log = LoggerFactory.getLogger(DatosMiembros.class);

    private final UsuarioClient usuarios;
    private final RecargaClient recargas;

    public DatosMiembros(UsuarioClient usuarios, RecargaClient recargas) {
        this.usuarios = usuarios;
        this.recargas = recargas;
    }

    public MiFamiliaResponse completar(FamiliaResponse familia, String autorizacion) {
        List<UUID> ids = familia.miembros().stream().map(FamiliaResponse.Miembro::usuarioId).toList();
        List<UUID> dependientes = familia.miembros().stream()
                .filter(m -> !m.esTitular())
                .map(FamiliaResponse.Miembro::usuarioId)
                .toList();
        Map<UUID, UsuarioResponse> datos = buscarUsuarios(ids, autorizacion);
        Map<UUID, BigDecimal> recargado = buscarRecargado(dependientes, autorizacion);

        List<MiFamiliaResponse.Miembro> miembros = familia.miembros().stream().map(m -> {
            UsuarioResponse u = datos.get(m.usuarioId());
            String nombre = u == null ? null : (u.nombre() + " " + u.apellido()).trim();
            return new MiFamiliaResponse.Miembro(m.id(), m.usuarioId(), m.esTitular(), m.rolEnGrupo(),
                    m.parentesco(), m.limiteMensualRecarga(), m.fechaAlta(), nombre,
                    u == null ? null : u.cedula(), recargado.get(m.usuarioId()));
        }).toList();
        return new MiFamiliaResponse(familia.id(), familia.nombre(), familia.estado(), familia.fechaCreacion(),
                familia.titularId(), miembros);
    }

    private Map<UUID, UsuarioResponse> buscarUsuarios(List<UUID> ids, String autorizacion) {
        try {
            return usuarios.buscarPorIds(ids, autorizacion).stream()
                    .collect(Collectors.toMap(UsuarioResponse::id, Function.identity(), (a, b) -> a));
        } catch (FeignException e) {
            log.warn("No se pudieron consultar los nombres en usuarios-service: {}", e.getMessage());
            return Map.of();
        }
    }

    private Map<UUID, BigDecimal> buscarRecargado(List<UUID> ids, String autorizacion) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            return recargas.recargadoMes(ids, autorizacion).stream()
                    .collect(Collectors.toMap(RecargadoMesResponse::usuarioId, RecargadoMesResponse::recargado,
                            (a, b) -> a));
        } catch (FeignException e) {
            log.warn("No se pudo consultar lo recargado del mes en recargas-service: {}", e.getMessage());
            return Map.of();
        }
    }
}
