package com.sgiri.incidencias.repo;

import com.sgiri.incidencias.domain.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, String> {

    Optional<Ticket> findByNumber(String number);
}
