package com.sgiri.incidencias.repo;

import com.sgiri.incidencias.domain.Historial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistorialRepository extends JpaRepository<Historial, String> {

    List<Historial> findByTicketIdOrderByOccurredAtAsc(String ticketId);
}
