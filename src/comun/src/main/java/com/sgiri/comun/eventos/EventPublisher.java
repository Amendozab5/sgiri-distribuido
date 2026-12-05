package com.sgiri.comun.eventos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Publica el sobre común de eventos en RabbitMQ. Es best-effort. */
@Component
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    @Value("${spring.application.name:servicio}")
    private String producer;

    public EventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(String eventType, Map<String, Object> data) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", UUID.randomUUID().toString());
        envelope.put("eventType", eventType);
        envelope.put("occurredAt", OffsetDateTime.now().toString());
        envelope.put("producer", producer);
        envelope.put("version", 1);
        envelope.put("data", data);
        try {
            rabbitTemplate.convertAndSend("sgiri.eventos", eventType, envelope);
        } catch (Exception exc) {
            log.warn("no se pudo publicar {}: {}", eventType, exc.getMessage());
        }
    }
}
