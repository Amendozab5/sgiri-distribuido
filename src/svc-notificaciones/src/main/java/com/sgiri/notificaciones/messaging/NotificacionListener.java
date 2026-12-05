package com.sgiri.notificaciones.messaging;

import com.sgiri.notificaciones.config.ColaConfig;
import com.sgiri.notificaciones.domain.Notificacion;
import com.sgiri.notificaciones.repo.NotificacionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class NotificacionListener {

    private static final Logger log = LoggerFactory.getLogger(NotificacionListener.class);

    private final NotificacionRepository notificaciones;

    public NotificacionListener(NotificacionRepository notificaciones) {
        this.notificaciones = notificaciones;
    }

    @RabbitListener(queues = ColaConfig.COLA)
    @SuppressWarnings("unchecked")
    public void recibir(Map<String, Object> sobre) {
        String tipo = String.valueOf(sobre.get("eventType"));
        Object datosObjeto = sobre.get("data");
        if (!(datosObjeto instanceof Map<?, ?> datos)) {
            return;
        }
        Object usuarioObjeto = datos.get("notifyUserId") != null
                ? datos.get("notifyUserId")
                : datos.get("actorId");
        if (usuarioObjeto == null) {
            return;
        }
        String usuario = usuarioObjeto.toString();
        String detalle = datos.get("number") != null
                ? datos.get("number").toString()
                : String.valueOf(datos.get("ticketId"));

        String codigo;
        String titulo;
        switch (tipo) {
            case "ticket.creado" -> {
                codigo = "TICKET_CREADO";
                titulo = "Incidencia registrada";
            }
            case "ticket.asignado" -> {
                codigo = "TICKET_ASIGNADO";
                titulo = "Incidencia asignada";
            }
            case "ticket.estado_cambiado" -> {
                codigo = "TICKET_ESTADO";
                titulo = "Cambio de estado";
            }
            case "visita.finalizada" -> {
                codigo = "VISITA_PROGRAMADA";
                titulo = "Visita finalizada";
            }
            case "documento.cargado" -> {
                codigo = "DOCUMENTO_CARGADO";
                titulo = "Documento cargado";
            }
            default -> {
                codigo = "EVENTO";
                titulo = tipo;
            }
        }

        Notificacion notificacion = new Notificacion();
        notificacion.setUserId(usuario);
        notificacion.setType(codigo);
        notificacion.setTitle(titulo);
        notificacion.setBody("Evento " + tipo + ": " + detalle);
        notificaciones.save(notificacion);
        log.info("notificación {} para {}", codigo, usuario);
    }
}
