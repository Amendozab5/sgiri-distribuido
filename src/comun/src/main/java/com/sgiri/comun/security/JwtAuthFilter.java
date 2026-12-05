package com.sgiri.comun.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sgiri.comun.web.Problem;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Valida el JWT en cada servicio, además del gateway. Así una petición que
 * llegue a la red interna sin pasar por el borde sigue siendo rechazada.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.startsWith("/api/v1")) {
            path = path.substring("/api/v1".length());
        }
        return path.equals("/auth/login")
                || path.equals("/auth/refresh")
                || path.startsWith("/auth/password/")
                || path.startsWith("/public/")
                || path.startsWith("/actuator/")
                || path.equals("/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            escribirError(request, response, "TOKEN_INVALID", "No autenticado",
                    "Falta el encabezado Authorization.");
            return;
        }
        try {
            Claims claims = jwtService.parse(header.substring(7));
            String role = claims.get("role", String.class);
            String name = claims.get("name", String.class);
            request.setAttribute("sgiri.user", new CurrentUser(claims.getSubject(), role, name));
        } catch (ExpiredJwtException exc) {
            escribirError(request, response, "TOKEN_EXPIRED", "Token expirado",
                    "Renueve el token con /auth/refresh.");
            return;
        } catch (JwtException | IllegalArgumentException exc) {
            escribirError(request, response, "TOKEN_INVALID", "Token inválido",
                    "La firma o los claims no son válidos.");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void escribirError(HttpServletRequest request, HttpServletResponse response,
                               String code, String title, String detail) throws IOException {
        Object cid = request.getAttribute("correlationId");
        Problem problem = new Problem(
                "https://errors.sgiri.example/" + code.toLowerCase(),
                title,
                401,
                detail,
                request.getRequestURI(),
                code,
                cid == null ? "" : cid.toString(),
                null);
        response.setStatus(401);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        MAPPER.writeValue(response.getWriter(), problem);
    }
}
