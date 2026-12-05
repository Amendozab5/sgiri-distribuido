package com.sgiri.incidencias.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "idempotencia")
@Getter
@Setter
@NoArgsConstructor
public class Idempotencia {

    @Id
    private String key;

    @Column(nullable = false)
    private String ticketId;
}
