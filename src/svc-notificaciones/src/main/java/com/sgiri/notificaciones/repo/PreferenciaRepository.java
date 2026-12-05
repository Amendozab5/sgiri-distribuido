package com.sgiri.notificaciones.repo;

import com.sgiri.notificaciones.domain.Preferencia;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PreferenciaRepository extends JpaRepository<Preferencia, String> {
}
