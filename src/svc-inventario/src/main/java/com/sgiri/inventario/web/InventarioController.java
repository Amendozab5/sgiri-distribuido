package com.sgiri.inventario.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Esqueleto de {@code svc-inventario}. Implementa el healthcheck y un endpoint de
 * lectura para que el gateway y el compose lo puedan demostrar; la funcionalidad
 * completa se desarrolla en la entrega 3.
 */
@RestController
@RequestMapping
public class InventarioController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "svc-inventario");
    }

    @GetMapping("/inventory/items")
    public Map<String, Object> lectura() {
        return Map.of(
                "data", List.of(Map.of(
                        "id", "item-demo-1",
                        "sku", "ONT-HG8145V5",
                        "name", "ONT Huawei HG8145V5",
                        "stock", 18,
                        "minimumStock", 5,
                        "unit", "unidad")),
                "meta", Map.of("page", 1, "pageSize", 20, "total", 1, "totalPages", 1));
    }
}
