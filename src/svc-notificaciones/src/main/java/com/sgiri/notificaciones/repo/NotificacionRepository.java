package com.sgiri.notificaciones.repo;

import com.sgiri.notificaciones.domain.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificacionRepository extends JpaRepository<Notificacion, String> {

    List<Notificacion> findByUserIdOrderByCreatedAtDesc(String userId);
}
