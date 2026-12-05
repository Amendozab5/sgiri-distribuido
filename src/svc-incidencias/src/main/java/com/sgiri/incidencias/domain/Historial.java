package com.sgiri.incidencias.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "historial")
@Getter
@Setter
@NoArgsConstructor
public class Historial {

    @Id
    private String id = UUID.randomUUID().toString();

    @Column(nullable = false)
    private String ticketId;

    private String fromStatus;

    @Column(nullable = false)
    private String toStatus;

    private String actorId;
    private String note = "";

    @Column(nullable = false)
    private Instant occurredAt = Instant.now();
}
