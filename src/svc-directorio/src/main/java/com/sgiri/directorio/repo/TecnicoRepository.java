package com.sgiri.directorio.repo;

import com.sgiri.directorio.domain.Tecnico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TecnicoRepository extends JpaRepository<Tecnico, String> {

    Optional<Tecnico> findByEmployeeCode(String employeeCode);
}
