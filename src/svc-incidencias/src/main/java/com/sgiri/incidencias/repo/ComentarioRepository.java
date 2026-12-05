package com.sgiri.incidencias.repo;

import com.sgiri.incidencias.domain.Comentario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComentarioRepository extends JpaRepository<Comentario, String> {

    List<Comentario> findByTicketIdOrderByCreatedAtAsc(String ticketId);
}
