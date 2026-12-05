package com.sgiri.incidencias.repo;

import com.sgiri.incidencias.domain.Idempotencia;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotenciaRepository extends JpaRepository<Idempotencia, String> {
}
