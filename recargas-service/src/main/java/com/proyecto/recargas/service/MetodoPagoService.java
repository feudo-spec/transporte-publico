package com.proyecto.recargas.service;

import com.proyecto.recargas.dto.MetodoPagoRequest;
import com.proyecto.recargas.dto.MetodoPagoResponse;
import com.proyecto.recargas.entity.MetodoPago;
import com.proyecto.recargas.repository.MetodoPagoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MetodoPagoService {

    private final MetodoPagoRepository repository;

    @Transactional
    public MetodoPagoResponse crear(MetodoPagoRequest request, UUID usuarioId) {
        MetodoPago metodo = MetodoPago.builder()
                .usuarioId(usuarioId)
                .tipo(request.getTipo().trim().toUpperCase(Locale.ROOT))
                .alias(request.getAlias())
                .referencia(request.getReferencia())
                .activo(true)
                .build();
        // saveAndFlush: con ID UUID el INSERT se difiere y fechaCreacion saldría null en la respuesta.
        return toResponse(repository.saveAndFlush(metodo));
    }

    @Transactional(readOnly = true)
    public List<MetodoPagoResponse> listar(UUID usuarioId, boolean admin) {
        List<MetodoPago> metodos = admin ? repository.findAll() : repository.findByUsuarioId(usuarioId);
        return metodos.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<MetodoPagoResponse> listarPorUsuario(UUID usuarioId, UUID solicitante, boolean admin) {
        if (!admin && !usuarioId.equals(solicitante)) {
            throw new AccessDeniedException("No puede consultar métodos de pago de otro usuario");
        }
        return repository.findByUsuarioId(usuarioId).stream().map(this::toResponse).toList();
    }

    private MetodoPagoResponse toResponse(MetodoPago m) {
        return MetodoPagoResponse.builder()
                .id(m.getId())
                .usuarioId(m.getUsuarioId())
                .tipo(m.getTipo())
                .alias(m.getAlias())
                .referencia(m.getReferencia())
                .activo(m.getActivo())
                .fechaCreacion(m.getFechaCreacion())
                .build();
    }
}
