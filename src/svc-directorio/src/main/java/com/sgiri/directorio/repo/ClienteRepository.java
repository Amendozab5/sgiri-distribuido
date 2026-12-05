package com.sgiri.directorio.repo;

import com.sgiri.directorio.domain.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, String> {

    Optional<Cliente> findByTaxId(String taxId);
}
