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
@Table(name = "tickets")
@Getter
@Setter
@NoArgsConstructor
public class Ticket {

    @Id
    private String id = UUID.randomUUID().toString();

    @Column(nullable = false, unique = true)
    private String number;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(length = 4000)
    private String description = "";

    @Column(nullable = false)
    private String status = "ABIERTO";

    @Column(nullable = false)
    private String priority = "MEDIA";

    private String category = "";

    @Column(nullable = false)
    private String clientId;

    private String branchId;
    private String serviceId;
    private String technicianId;
    private Instant slaDueAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(nullable = false)
    private int version = 1;
}
