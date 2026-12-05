package com.sgiri.auditoria.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Esqueleto de {@code svc-auditoria}. Implementa el healthcheck y un endpoint de
 * lectura para que el gateway y el compose lo puedan demostrar; la funcionalidad
 * completa se desarrolla en la entrega 3.
 */
@RestController
@RequestMapping
public class AuditoriaController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "svc-auditoria");
    }

    @GetMapping("/audit/events")
    public Map<String, Object> lectura() {
        return Map.of(
                "data", List.of(Map.of(
                        "id", "evento-demo-1",
                        "occurredAt", "2026-12-02T15:04:05Z",
                        "actorId", "usuario-demo-1",
                        "action", "TICKET_STATUS_CHANGED",
                        "entityType", "TICKET",
                        "entityId", "ticket-demo-1",
                        "correlationId", "corr-demo-1",
                        "changes", Map.of("from", "ABIERTO", "to", "ASIGNADO"))),
                "meta", Map.of("page", 1, "pageSize", 20, "total", 1, "totalPages", 1));
    }
}
