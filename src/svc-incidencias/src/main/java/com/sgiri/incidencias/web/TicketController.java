package com.sgiri.incidencias.web;

import com.sgiri.comun.eventos.EventPublisher;
import com.sgiri.comun.resiliencia.ResilientClient;
import com.sgiri.comun.security.CurrentUser;
import com.sgiri.comun.web.PageResponse;
import com.sgiri.comun.web.ProblemException;
import com.sgiri.incidencias.domain.Comentario;
import com.sgiri.incidencias.domain.Historial;
import com.sgiri.incidencias.domain.Idempotencia;
import com.sgiri.incidencias.domain.Ticket;
import com.sgiri.incidencias.repo.ComentarioRepository;
import com.sgiri.incidencias.repo.HistorialRepository;
import com.sgiri.incidencias.repo.IdempotenciaRepository;
import com.sgiri.incidencias.repo.TicketRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping
public class TicketController {

    private static final Map<String, Set<String>> TRANSICIONES = Map.of(
            "ABIERTO", Set.of("ASIGNADO"),
            "ASIGNADO", Set.of("EN_PROCESO", "ABIERTO"),
            "EN_PROCESO", Set.of("RESUELTO"),
            "RESUELTO", Set.of("CERRADO", "REABIERTO"),
            "CERRADO", Set.of("REABIERTO"),
            "REABIERTO", Set.of("ASIGNADO", "EN_PROCESO"));
    private static final Map<String, Integer> HORAS_SLA = Map.of(
            "CRITICA", 4, "ALTA", 8, "MEDIA", 24, "BAJA", 72);
    private static final Set<String> PRIORIDADES = Set.of("BAJA", "MEDIA", "ALTA", "CRITICA");

    private final TicketRepository tickets;
    private final HistorialRepository historial;
    private final ComentarioRepository comentarios;
    private final IdempotenciaRepository idempotencia;
    private final ResilientClient resilient;
    private final EventPublisher eventos;

    @Value("${sgiri.directorio-url:http://localhost:8081}")
    private String directorioUrl;

    public TicketController(TicketRepository tickets, HistorialRepository historial,
                            ComentarioRepository comentarios, IdempotenciaRepository idempotencia,
                            ResilientClient resilient, EventPublisher eventos) {
        this.tickets = tickets;
        this.historial = historial;
        this.comentarios = comentarios;
        this.idempotencia = idempotencia;
        this.resilient = resilient;
        this.eventos = eventos;
    }

    @GetMapping("/tickets")
    public PageResponse<IncidenciasDtos.TicketResponse> listar(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String technicianId,
            @RequestParam(required = false) String clientId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize) {
        List<IncidenciasDtos.TicketResponse> filtrados = tickets.findAll().stream()
                .filter(t -> status == null || t.getStatus().equals(status))
                .filter(t -> priority == null || t.getPriority().equals(priority))
                .filter(t -> technicianId == null || technicianId.equals(t.getTechnicianId()))
                .filter(t -> clientId == null || clientId.equals(t.getClientId()))
                .sorted(Comparator.comparing(Ticket::getCreatedAt).reversed())
                .map(this::toResponse)
                .toList();
        return paginar(filtrados, page, pageSize);
    }

    @PostMapping("/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public IncidenciasDtos.TicketResponse crear(
            @Valid @RequestBody IncidenciasDtos.TicketCreate request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestAttribute("sgiri.user") CurrentUser user,
            HttpServletRequest servletRequest) {
        if (!PRIORIDADES.contains(request.priority())) {
            throw new ProblemException(400, "VALIDATION_ERROR", "Prioridad inválida",
                    "priority debe ser BAJA, MEDIA, ALTA o CRITICA.");
        }
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existente = idempotencia.findById(idempotencyKey);
            if (existente.isPresent()) {
                return toResponse(buscar(existente.get().getTicketId()));
            }
        }
        validarCliente(request.clientId(), authorization, cid(servletRequest));

        long total = tickets.count();
        Ticket ticket = new Ticket();
        ticket.setNumber(String.format("SGIRI-%d-%06d", Year.now().getValue(), total + 1));
        ticket.setTitle(request.title());
        ticket.setDescription(request.description());
        ticket.setStatus("ABIERTO");
        ticket.setPriority(request.priority());
        ticket.setCategory(request.category() == null ? "" : request.category());
        ticket.setClientId(request.clientId());
        ticket.setBranchId(request.branchId());
        ticket.setServiceId(request.serviceId());
        ticket.setSlaDueAt(Instant.now().plus(Duration.ofHours(HORAS_SLA.get(request.priority()))));
        tickets.save(ticket);

        registrarHistorial(ticket.getId(), null, "ABIERTO", user.id(), "Alta de la incidencia");
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Idempotencia registro = new Idempotencia();
            registro.setKey(idempotencyKey);
            registro.setTicketId(ticket.getId());
            idempotencia.save(registro);
        }
        eventos.publish("ticket.creado", Map.of(
                "ticketId", ticket.getId(), "number", ticket.getNumber(),
                "priority", ticket.getPriority(), "clientId", ticket.getClientId(),
                "notifyUserId", user.id()));
        return toResponse(ticket);
    }

    @GetMapping("/tickets/{id}")
    public IncidenciasDtos.TicketResponse obtener(@PathVariable String id) {
        return toResponse(buscar(id));
    }

    @PatchMapping("/tickets/{id}")
    @Transactional
    public IncidenciasDtos.TicketResponse actualizar(@PathVariable String id,
                                                     @Valid @RequestBody IncidenciasDtos.TicketUpdate request) {
        Ticket ticket = buscar(id);
        verificarVersion(ticket, request.expectedVersion());
        if (request.title() != null) {
            ticket.setTitle(request.title());
        }
        if (request.description() != null) {
            ticket.setDescription(request.description());
        }
        if (request.priority() != null) {
            if (!PRIORIDADES.contains(request.priority())) {
                throw new ProblemException(400, "VALIDATION_ERROR", "Prioridad inválida",
                        "priority debe ser BAJA, MEDIA, ALTA o CRITICA.");
            }
            ticket.setPriority(request.priority());
            ticket.setSlaDueAt(ticket.getCreatedAt().plus(Duration.ofHours(HORAS_SLA.get(request.priority()))));
        }
        if (request.category() != null) {
            ticket.setCategory(request.category());
        }
        ticket.setVersion(ticket.getVersion() + 1);
        ticket.setUpdatedAt(Instant.now());
        tickets.save(ticket);
        return toResponse(ticket);
    }

    @PostMapping("/tickets/{id}/assign")
    @Transactional
    public IncidenciasDtos.TicketResponse asignar(
            @PathVariable String id, @Valid @RequestBody IncidenciasDtos.AssignmentRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestAttribute("sgiri.user") CurrentUser user, HttpServletRequest servletRequest) {
        Ticket ticket = buscar(id);
        verificarVersion(ticket, request.expectedVersion());
        if (!Set.of("ABIERTO", "ASIGNADO", "REABIERTO").contains(ticket.getStatus())) {
            throw new ProblemException(409, "INVALID_STATE_TRANSITION", "Transición inválida",
                    "No se asigna una incidencia en estado " + ticket.getStatus() + ".");
        }
        validarTecnico(request.technicianId(), authorization, cid(servletRequest));
        String anterior = ticket.getTechnicianId();
        ticket.setTechnicianId(request.technicianId());
        ticket.setStatus("ASIGNADO");
        ticket.setVersion(ticket.getVersion() + 1);
        ticket.setUpdatedAt(Instant.now());
        tickets.save(ticket);
        registrarHistorial(ticket.getId(), anterior == null ? "ABIERTO" : "ASIGNADO", "ASIGNADO",
                user.id(), request.reason() == null ? "Asignación de técnico" : request.reason());
        eventos.publish("ticket.asignado", Map.of(
                "ticketId", ticket.getId(), "technicianId", ticket.getTechnicianId(),
                "actorId", user.id(), "notifyUserId", user.id()));
        return toResponse(ticket);
    }

    @PostMapping("/tickets/{id}/status")
    @Transactional
    public IncidenciasDtos.TicketResponse cambiarEstado(
            @PathVariable String id, @Valid @RequestBody IncidenciasDtos.StatusRequest request,
            @RequestAttribute("sgiri.user") CurrentUser user) {
        Ticket ticket = buscar(id);
        verificarVersion(ticket, request.expectedVersion());
        Set<String> permitidos = TRANSICIONES.getOrDefault(ticket.getStatus(), Set.of());
        if (!permitidos.contains(request.status())) {
            throw new ProblemException(409, "INVALID_STATE_TRANSITION", "Transición inválida",
                    "No se permite pasar de " + ticket.getStatus() + " a " + request.status() + ".");
        }
        String anterior = ticket.getStatus();
        ticket.setStatus(request.status());
        ticket.setVersion(ticket.getVersion() + 1);
        ticket.setUpdatedAt(Instant.now());
        tickets.save(ticket);
        registrarHistorial(ticket.getId(), anterior, request.status(), user.id(),
                request.note() == null ? "" : request.note());
        eventos.publish("ticket.estado_cambiado", Map.of(
                "ticketId", ticket.getId(), "from", anterior, "to", request.status(),
                "actorId", user.id(), "notifyUserId", user.id()));
        return toResponse(ticket);
    }

    @PostMapping("/tickets/{id}/rating")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> calificar(@PathVariable String id,
                                         @Valid @RequestBody IncidenciasDtos.RatingRequest request,
                                         @RequestAttribute("sgiri.user") CurrentUser user) {
        Ticket ticket = buscar(id);
        if (!"CERRADO".equals(ticket.getStatus())) {
            throw new ProblemException(409, "INVALID_STATE_TRANSITION", "Ticket no cerrado",
                    "Solo se califica un ticket cerrado.");
        }
        Comentario comentario = new Comentario();
        comentario.setTicketId(ticket.getId());
        comentario.setAuthorId(user.id());
        comentario.setBody(("CSAT " + request.score() + "/5. " + (request.comment() == null ? "" : request.comment())).trim());
        comentario.setInternal(true);
        comentarios.save(comentario);
        return Map.of("ticketId", ticket.getId(), "score", request.score(), "registered", true);
    }

    @GetMapping("/tickets/{id}/history")
    public List<IncidenciasDtos.HistoryResponse> historial(@PathVariable String id) {
        buscar(id);
        return historial.findByTicketIdOrderByOccurredAtAsc(id).stream()
                .map(h -> new IncidenciasDtos.HistoryResponse(h.getId(), h.getTicketId(),
                        h.getFromStatus(), h.getToStatus(), h.getActorId(), h.getNote(), h.getOccurredAt()))
                .toList();
    }

    @GetMapping("/tickets/{id}/comments")
    public PageResponse<IncidenciasDtos.CommentResponse> listarComentarios(
            @PathVariable String id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize) {
        buscar(id);
        List<IncidenciasDtos.CommentResponse> todos = comentarios.findByTicketIdOrderByCreatedAtAsc(id).stream()
                .map(c -> new IncidenciasDtos.CommentResponse(c.getId(), c.getTicketId(), c.getAuthorId(),
                        c.getBody(), c.isInternal(), c.getCreatedAt()))
                .toList();
        return paginar(todos, page, pageSize);
    }

    @PostMapping("/tickets/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public IncidenciasDtos.CommentResponse comentar(@PathVariable String id,
                                                    @Valid @RequestBody IncidenciasDtos.CommentCreate request,
                                                    @RequestAttribute("sgiri.user") CurrentUser user) {
        buscar(id);
        Comentario comentario = new Comentario();
        comentario.setTicketId(id);
        comentario.setAuthorId(user.id());
        comentario.setBody(request.body());
        comentario.setInternal(Boolean.TRUE.equals(request.internal()));
        comentarios.save(comentario);
        return new IncidenciasDtos.CommentResponse(comentario.getId(), comentario.getTicketId(),
                comentario.getAuthorId(), comentario.getBody(), comentario.isInternal(), comentario.getCreatedAt());
    }

    @GetMapping("/public/tickets/{number}")
    public IncidenciasDtos.PublicTicketResponse publico(@PathVariable String number) {
        Ticket ticket = tickets.findByNumber(number)
                .orElseThrow(() -> new ProblemException(404, "RESOURCE_NOT_FOUND",
                        "Ticket no encontrado", "No existe ese número de ticket."));
        return new IncidenciasDtos.PublicTicketResponse(ticket.getNumber(), ticket.getStatus(),
                ticket.getUpdatedAt(), ticket.getSlaDueAt());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "svc-incidencias");
    }

    private Ticket buscar(String id) {
        return tickets.findById(id)
                .orElseThrow(() -> new ProblemException(404, "RESOURCE_NOT_FOUND",
                        "Incidencia no encontrada", "No existe el ticket solicitado."));
    }

    private void verificarVersion(Ticket ticket, Integer esperada) {
        if (esperada == null || ticket.getVersion() != esperada) {
            throw new ProblemException(409, "VERSION_CONFLICT", "Conflicto de versión",
                    "La incidencia cambió: versión actual " + ticket.getVersion() + ".");
        }
    }

    private void registrarHistorial(String ticketId, String desde, String hasta, String actor, String nota) {
        Historial registro = new Historial();
        registro.setTicketId(ticketId);
        registro.setFromStatus(desde);
        registro.setToStatus(hasta);
        registro.setActorId(actor);
        registro.setNote(nota);
        historial.save(registro);
    }

    private void validarCliente(String clientId, String authorization, String correlationId) {
        try {
            Map<?, ?> cliente = resilient.get("directorio", directorioUrl + "/clients/" + clientId,
                    Map.class, authorization, correlationId);
            if (cliente == null || cliente.get("id") == null) {
                throw new ProblemException(422, "VALIDATION_ERROR", "Cliente inválido",
                        "El cliente no existe en el directorio.");
            }
        } catch (ProblemException exc) {
            if (exc.getStatus() == 404) {
                throw new ProblemException(422, "VALIDATION_ERROR", "Cliente inválido",
                        "El cliente no existe en el directorio.");
            }
            throw exc;
        }
    }

    private void validarTecnico(String technicianId, String authorization, String correlationId) {
        try {
            Map<?, ?> tecnico = resilient.get("directorio", directorioUrl + "/technicians/" + technicianId,
                    Map.class, authorization, correlationId);
            if (tecnico == null || tecnico.get("id") == null) {
                throw new ProblemException(422, "VALIDATION_ERROR", "Técnico inválido",
                        "El técnico no existe en el directorio.");
            }
            if (Boolean.FALSE.equals(tecnico.get("active"))) {
                throw new ProblemException(409, "INVALID_STATE_TRANSITION", "Técnico inactivo",
                        "No se asigna a un técnico inactivo.");
            }
        } catch (ProblemException exc) {
            if (exc.getStatus() == 404) {
                throw new ProblemException(422, "VALIDATION_ERROR", "Técnico inválido",
                        "El técnico no existe en el directorio.");
            }
            throw exc;
        }
    }

    private IncidenciasDtos.TicketResponse toResponse(Ticket t) {
        return new IncidenciasDtos.TicketResponse(t.getId(), t.getNumber(), t.getTitle(),
                t.getDescription(), t.getStatus(), t.getPriority(), t.getCategory(), t.getClientId(),
                t.getBranchId(), t.getServiceId(), t.getTechnicianId(), t.getSlaDueAt(),
                slaStatus(t), t.getCreatedAt(), t.getUpdatedAt(), t.getVersion());
    }

    private static String slaStatus(Ticket t) {
        if ("CERRADO".equals(t.getStatus())) {
            return "CUMPLIDO";
        }
        if (t.getSlaDueAt() == null) {
            return "EN_TIEMPO";
        }
        long restante = Duration.between(Instant.now(), t.getSlaDueAt()).toSeconds();
        if (restante < 0) {
            return "VENCIDO";
        }
        return restante < 3600 ? "POR_VENCER" : "EN_TIEMPO";
    }

    private static String cid(HttpServletRequest request) {
        Object cid = request.getAttribute("correlationId");
        return cid == null ? "" : cid.toString();
    }

    private static <T> PageResponse<T> paginar(List<T> todos, int page, int pageSize) {
        int p = Math.max(1, page);
        int size = Math.min(100, Math.max(1, pageSize));
        int from = Math.min((p - 1) * size, todos.size());
        int to = Math.min(from + size, todos.size());
        return PageResponse.of(todos.subList(from, to), p, size, todos.size());
    }
}
