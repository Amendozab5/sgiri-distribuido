package com.sgiri.comun.security;

/** Identidad ya validada que los controladores reciben como atributo de la petición. */
public record CurrentUser(String id, String role, String name) {
}
