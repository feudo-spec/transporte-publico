package com.transporte.usuarios.messaging;

import com.transporte.usuarios.config.RabbitConfig;
import com.transporte.usuarios.service.UsuarioService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class UsuarioRegistradoListener {

    private final UsuarioService usuarioService;
    private final ObjectMapper objectMapper;

    public UsuarioRegistradoListener(UsuarioService usuarioService, ObjectMapper objectMapper) {
        this.usuarioService = usuarioService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.COLA_USUARIO_REGISTRADO)
    public void recibir(Message mensaje) {
        UsuarioRegistradoDatos datos;
        try {
            JsonNode evento = objectMapper.readTree(mensaje.getBody());
            datos = objectMapper.treeToValue(evento.path("datos"), UsuarioRegistradoDatos.class);
        } catch (JacksonException ex) {
            throw new AmqpRejectAndDontRequeueException("Evento UsuarioRegistrado con formato invalido", ex);
        }
        if (datos == null || datos.idUsuario() == null || datos.cedula() == null || datos.correo() == null
                || datos.nombres() == null || datos.apellidos() == null) {
            throw new AmqpRejectAndDontRequeueException("Evento UsuarioRegistrado incompleto");
        }
        usuarioService.crearPerfil(datos);
    }
}
