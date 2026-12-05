package com.sgiri.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sgiri.comun.resiliencia.CircuitBreaker;
import com.sgiri.comun.security.CurrentUser;
import com.sgiri.comun.web.Problem;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Enruta /api/v1/** al servicio correspondiente y degrada con 503/504. */
@RestController
public class ProxyController {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<String, String> PREFIJOS = Map.ofEntries(
            Map.entry("auth", "identidad"),
            Map.entry("tickets", "incidencias"),
            Map.entry("public", "incidencias"),
            Map.entry("technicians", "directorio"),
            Map.entry("clients", "directorio"),
            Map.entry("branches", "directorio"),
            Map.entry("catalogs", "directorio"),
            Map.entry("visits", "campo"),
            Map.entry("inventory", "inventario"),
            Map.entry("documents", "documentos"),
            Map.entry("notifications", "notificaciones"),
            Map.entry("analytics", "analitica"),
            Map.entry("reports", "analitica"),
            Map.entry("audit", "auditoria"));

    @Value("${gateway.identidad-url:http://localhost:8081}")
    private String identidadUrl;
    @Value("${gateway.incidencias-url:http://localhost:8082}")
    private String incidenciasUrl;
    @Value("${gateway.directorio-url:http://localhost:8083}")
    private String directorioUrl;
    @Value("${gateway.notificaciones-url:http://localhost:8084}")
    private String notificacionesUrl;
    @Value("${gateway.campo-url:http://localhost:8085}")
    private String campoUrl;
    @Value("${gateway.inventario-url:http://localhost:8086}")
    private String inventarioUrl;
    @Value("${gateway.documentos-url:http://localhost:8087}")
    private String documentosUrl;
    @Value("${gateway.analitica-url:http://localhost:8088}")
    private String analiticaUrl;
    @Value("${gateway.auditoria-url:http://localhost:8089}")
    private String auditoriaUrl;

    @Value("${gateway.timeout-seconds:10}")
    private int timeoutSeconds;

    private final Map<String, String> servicios = new LinkedHashMap<>();
    private final Map<String, CircuitBreaker> disyuntores = new ConcurrentHashMap<>();
    private HttpClient cliente;

    @PostConstruct
    void init() {
        servicios.put("identidad", identidadUrl);
        servicios.put("incidencias", incidenciasUrl);
        servicios.put("directorio", directorioUrl);
        servicios.put("notificaciones", notificacionesUrl);
        servicios.put("campo", campoUrl);
        servicios.put("inventario", inventarioUrl);
        servicios.put("documentos", documentosUrl);
        servicios.put("analitica", analiticaUrl);
        servicios.put("auditoria", auditoriaUrl);
        cliente = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @RequestMapping(value = "/api/v1/**", method = {RequestMethod.GET, RequestMethod.POST,
            RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE,
            RequestMethod.OPTIONS, RequestMethod.HEAD})
    public ResponseEntity<byte[]> enrutar(HttpServletRequest request) throws IOException {
        String path = request.getRequestURI().substring("/api/v1".length());
        String[] partes = path.split("/");
        String primero = partes.length > 1 ? partes[1] : "";
        String servicio = PREFIJOS.get(primero);
        if (servicio == null) {
            return problema(404, "RESOURCE_NOT_FOUND", "Ruta no encontrada",
                    "No hay servicio para " + path, request);
        }
        String base = servicios.get(servicio);
        String destino = base + path
                + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
        CircuitBreaker disyuntor = disyuntores.computeIfAbsent(servicio,
                clave -> new CircuitBreaker(5, 15_000L));
        if (!disyuntor.allow()) {
            return problema(503, "DEPENDENCY_UNAVAILABLE", "Servicio no disponible",
                    "El disyuntor de " + servicio + " está abierto.", request);
        }

        byte[] cuerpo = request.getInputStream().readAllBytes();
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(destino))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .method(request.getMethod(), cuerpo.length == 0
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(cuerpo));
        copiar(request, builder, "Authorization");
        copiar(request, builder, "Content-Type");
        copiar(request, builder, "Accept");
        copiar(request, builder, "Idempotency-Key");
        copiar(request, builder, "X-Correlation-Id");
        Object atributo = request.getAttribute("sgiri.user");
        if (atributo instanceof CurrentUser user) {
            builder.header("X-User-Id", user.id());
            builder.header("X-User-Role", user.role());
        }

        HttpRequest peticion = builder.build();
        boolean idempotente = "GET".equalsIgnoreCase(request.getMethod())
                || request.getHeader("Idempotency-Key") != null;
        int intentos = idempotente ? 3 : 1;
        HttpResponse<byte[]> respuesta = null;
        Exception ultimoError = null;
        for (int intento = 0; intento < intentos; intento++) {
            try {
                respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofByteArray());
                if (respuesta.statusCode() >= 500 && intento < intentos - 1) {
                    Thread.sleep(150L * (intento + 1));
                    continue;
                }
                break;
            } catch (IOException exc) {
                ultimoError = exc;
                if (intento < intentos - 1) {
                    try {
                        Thread.sleep(150L * (intento + 1));
                    } catch (InterruptedException interrumpido) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            } catch (InterruptedException exc) {
                Thread.currentThread().interrupt();
                ultimoError = exc;
                break;
            }
        }

        if (respuesta == null) {
            disyuntor.failure();
            if (ultimoError instanceof HttpTimeoutException) {
                return problema(504, "UPSTREAM_TIMEOUT", "Tiempo de espera agotado",
                        servicio + " no respondió en " + timeoutSeconds + " s.", request);
            }
            return problema(503, "DEPENDENCY_UNAVAILABLE", "Servicio no disponible",
                    "No se pudo contactar a " + servicio + ".", request);
        }
        if (respuesta.statusCode() >= 500) {
            disyuntor.failure();
            return problema(503, "DEPENDENCY_UNAVAILABLE", "Servicio no disponible",
                    servicio + " respondió " + respuesta.statusCode(), request);
        }
        disyuntor.success();
        ResponseEntity.BodyBuilder salida = ResponseEntity.status(respuesta.statusCode());
        respuesta.headers().firstValue("Content-Type").ifPresent(v -> salida.header("Content-Type", v));
        respuesta.headers().firstValue("Location").ifPresent(v -> salida.header("Location", v));
        respuesta.headers().firstValue("Retry-After").ifPresent(v -> salida.header("Retry-After", v));
        return salida.body(respuesta.body());
    }

    private static void copiar(HttpServletRequest request, HttpRequest.Builder builder, String nombre) {
        String valor = request.getHeader(nombre);
        if (valor != null && !valor.isBlank()) {
            builder.header(nombre, valor);
        }
    }

    private ResponseEntity<byte[]> problema(int status, String code, String title, String detail,
                                            HttpServletRequest request) throws IOException {
        Object cid = request.getAttribute("correlationId");
        Problem problem = new Problem("https://errors.sgiri.example/" + code.toLowerCase(),
                title, status, detail, request.getRequestURI(), code,
                cid == null ? "" : cid.toString(), null);
        return ResponseEntity.status(status)
                .header("Content-Type", "application/problem+json")
                .header("Retry-After", "15")
                .body(MAPPER.writeValueAsBytes(problem));
    }
}
