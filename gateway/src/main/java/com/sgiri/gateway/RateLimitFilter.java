package com.sgiri.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sgiri.comun.security.CurrentUser;
import com.sgiri.comun.web.Problem;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Cuota por usuario o IP; usa Redis y cae a memoria si Redis no responde. */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 5)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final StringRedisTemplate redis;
    private final Map<String, Deque<Long>> memoria = new ConcurrentHashMap<>();

    @Value("${gateway.rate-limit:120}")
    private int limiteGeneral;

    @Value("${gateway.rate-limit-login:10}")
    private int limiteLogin;

    public RateLimitFilter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        Object atributo = request.getAttribute("sgiri.user");
        String sujeto = atributo instanceof CurrentUser user ? user.id() : request.getRemoteAddr();
        int limite = path.endsWith("/auth/login") ? limiteLogin : limiteGeneral;
        if (!permitir("rl:" + sujeto, limite)) {
            Object cid = request.getAttribute("correlationId");
            Problem problem = new Problem("https://errors.sgiri.example/rate_limited",
                    "Demasiadas solicitudes", 429,
                    "Se superó el límite de " + limite + " solicitudes por minuto.",
                    request.getRequestURI(), "RATE_LIMITED",
                    cid == null ? "" : cid.toString(), null);
            response.setStatus(429);
            response.setHeader("Retry-After", "30");
            response.setContentType("application/problem+json");
            response.setCharacterEncoding("UTF-8");
            MAPPER.writeValue(response.getWriter(), problem);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean permitir(String clave, int limite) {
        try {
            Long total = redis.opsForValue().increment(clave);
            if (total != null && total == 1L) {
                redis.expire(clave, Duration.ofSeconds(60));
            }
            if (total != null) {
                return total <= limite;
            }
        } catch (Exception ignored) {
            // Redis caído: se usa el contador en memoria.
        }
        Deque<Long> cola = memoria.computeIfAbsent(clave, k -> new ArrayDeque<>());
        long ahora = System.currentTimeMillis();
        synchronized (cola) {
            while (!cola.isEmpty() && ahora - cola.peekFirst() > 60_000L) {
                cola.pollFirst();
            }
            if (cola.size() >= limite) {
                return false;
            }
            cola.addLast(ahora);
            return true;
        }
    }
}
