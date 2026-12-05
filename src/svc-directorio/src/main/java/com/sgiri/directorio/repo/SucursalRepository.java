package com.sgiri.directorio.repo;

import com.sgiri.directorio.domain.Sucursal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SucursalRepository extends JpaRepository<Sucursal, String> {
}
