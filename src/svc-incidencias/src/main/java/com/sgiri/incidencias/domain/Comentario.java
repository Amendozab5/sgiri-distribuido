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
@Table(name = "comentarios")
@Getter
@Setter
@NoArgsConstructor
public class Comentario {

    @Id
    private String id = UUID.randomUUID().toString();

    @Column(nullable = false)
    private String ticketId;

    @Column(nullable = false)
    private String authorId;

    @Column(nullable = false, length = 2000)
    private String body;

    private boolean internal = false;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();
}
