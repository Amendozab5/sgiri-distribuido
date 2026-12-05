package com.sgiri.incidencias.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class IncidenciasDtos {

    private IncidenciasDtos() {
    }

    public record TicketResponse(String id, String number, String title, String description,
                                 String status, String priority, String category, String clientId,
                                 String branchId, String serviceId, String technicianId,
                                 Instant slaDueAt, String slaStatus, Instant createdAt,
                                 Instant updatedAt, int version) {
    }

    public record TicketCreate(@NotBlank @Size(min = 5, max = 120) String title,
                               @NotBlank @Size(min = 10, max = 4000) String description,
                               @NotBlank String clientId, String branchId, String serviceId,
                               @NotBlank String priority, String category) {
    }

    public record TicketUpdate(String title, String description, String priority, String category,
                               @NotNull Integer expectedVersion) {
    }

    public record AssignmentRequest(@NotBlank String technicianId, String reason,
                                    @NotNull Integer expectedVersion) {
    }

    public record StatusRequest(@NotBlank String status, String note,
                                @NotNull Integer expectedVersion) {
    }

    public record RatingRequest(@Min(1) @Max(5) int score, String comment) {
    }

    public record CommentCreate(@NotBlank @Size(max = 2000) String body, Boolean internal) {
    }

    public record CommentResponse(String id, String ticketId, String authorId, String body,
                                  boolean internal, Instant createdAt) {
    }

    public record HistoryResponse(String id, String ticketId, String fromStatus, String toStatus,
                                  String actorId, String note, Instant occurredAt) {
    }

    public record PublicTicketResponse(String number, String status, Instant updatedAt,
                                       Instant estimatedResolutionAt) {
    }
}
