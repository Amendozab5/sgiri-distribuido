package com.sgiri.campo.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Esqueleto de {@code svc-campo}. Implementa el healthcheck y un endpoint de
 * lectura para que el gateway y el compose lo puedan demostrar; la funcionalidad
 * completa se desarrolla en la entrega 3.
 */
@RestController
@RequestMapping
public class VisitaController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "svc-campo");
    }

    @GetMapping("/visits")
    public Map<String, Object> lectura() {
        return Map.of(
                "data", List.of(Map.of(
                        "id", "visita-demo-1",
                        "ticketId", "ticket-demo-1",
                        "technicianId", "tecnico-demo-1",
                        "scheduledAt", "2026-12-04T09:00:00Z",
                        "status", "PROGRAMADA",
                        "address", "Av. Walter Andrade y calle 7")),
                "meta", Map.of("page", 1, "pageSize", 20, "total", 1, "totalPages", 1));
    }
}
