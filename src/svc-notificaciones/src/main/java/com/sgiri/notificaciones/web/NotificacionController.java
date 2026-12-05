package com.sgiri.notificaciones.web;

import com.sgiri.comun.security.CurrentUser;
import com.sgiri.comun.web.PageResponse;
import com.sgiri.comun.web.ProblemException;
import com.sgiri.notificaciones.domain.Notificacion;
import com.sgiri.notificaciones.domain.Preferencia;
import com.sgiri.notificaciones.repo.NotificacionRepository;
import com.sgiri.notificaciones.repo.PreferenciaRepository;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping
public class NotificacionController {

    private final NotificacionRepository notificaciones;
    private final PreferenciaRepository preferencias;

    public NotificacionController(NotificacionRepository notificaciones, PreferenciaRepository preferencias) {
        this.notificaciones = notificaciones;
        this.preferencias = preferencias;
    }

    public record NotificacionResponse(String id, String userId, String type, String title,
                                       String body, boolean read, Instant createdAt) {
    }

    public record PreferenciaRequest(@NotNull Boolean email, @NotNull Boolean web, List<String> categories) {
    }

    @GetMapping("/notifications")
    public PageResponse<NotificacionResponse> listar(
            @RequestParam(name = "unreadOnly", required = false) Boolean unreadOnly,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize,
            @RequestAttribute("sgiri.user") CurrentUser user) {
        List<NotificacionResponse> todos = notificaciones.findByUserIdOrderByCreatedAtDesc(user.id()).stream()
                .filter(n -> unreadOnly == null || !n.isLeida() == unreadOnly)
                .map(n -> new NotificacionResponse(n.getId(), n.getUserId(), n.getType(), n.getTitle(),
                        n.getBody(), n.isLeida(), n.getCreatedAt()))
                .toList();
        return paginar(todos, page, pageSize);
    }

    @PatchMapping("/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void marcarLeida(@PathVariable String id, @RequestAttribute("sgiri.user") CurrentUser user) {
        Notificacion notificacion = notificaciones.findById(id)
                .filter(n -> n.getUserId().equals(user.id()))
                .orElseThrow(() -> new ProblemException(404, "RESOURCE_NOT_FOUND",
                        "Notificación no encontrada", "No existe la notificación."));
        notificacion.setLeida(true);
        notificaciones.save(notificacion);
    }

    @PostMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void marcarTodas(@RequestAttribute("sgiri.user") CurrentUser user) {
        notificaciones.findByUserIdOrderByCreatedAtDesc(user.id()).forEach(n -> {
            n.setLeida(true);
            notificaciones.save(n);
        });
    }

    @GetMapping("/notifications/preferences")
    public Map<String, Object> obtenerPreferencias(@RequestAttribute("sgiri.user") CurrentUser user) {
        return preferencias.findById(user.id())
                .map(p -> Map.<String, Object>of("email", p.isEmail(), "web", p.isWeb(),
                        "categories", split(p.getCategories())))
                .orElseGet(() -> Map.of("email", true, "web", true, "categories", List.of()));
    }

    @PutMapping("/notifications/preferences")
    @Transactional
    public Map<String, Object> guardarPreferencias(@RequestAttribute("sgiri.user") CurrentUser user,
                                                   @RequestBody PreferenciaRequest request) {
        Preferencia preferencia = preferencias.findById(user.id()).orElseGet(() -> {
            Preferencia nueva = new Preferencia();
            nueva.setUserId(user.id());
            return nueva;
        });
        preferencia.setEmail(Boolean.TRUE.equals(request.email()));
        preferencia.setWeb(Boolean.TRUE.equals(request.web()));
        preferencia.setCategories(request.categories() == null ? "" : String.join(",", request.categories()));
        preferencias.save(preferencia);
        return Map.of("email", preferencia.isEmail(), "web", preferencia.isWeb(),
                "categories", split(preferencia.getCategories()));
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "svc-notificaciones");
    }

    private static List<String> split(String valor) {
        if (valor == null || valor.isBlank()) {
            return List.of();
        }
        return Arrays.stream(valor.split(",")).filter(s -> !s.isBlank()).toList();
    }

    private static <T> PageResponse<T> paginar(List<T> todos, int page, int pageSize) {
        int p = Math.max(1, page);
        int size = Math.min(100, Math.max(1, pageSize));
        int from = Math.min((p - 1) * size, todos.size());
        int to = Math.min(from + size, todos.size());
        return PageResponse.of(todos.subList(from, to), p, size, todos.size());
    }
}
