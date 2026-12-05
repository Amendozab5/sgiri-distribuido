package com.sgiri.comun.web;

import java.util.List;

/**
 * Formato único de error, alineado con RFC 7807 y con los campos que exige
 * el contrato OpenAPI (code y correlationId).
 */
public record Problem(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        String code,
        String correlationId,
        List<Violation> errors) {

    public record Violation(String field, String message) {
    }
}
