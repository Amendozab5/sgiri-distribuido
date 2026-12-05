package com.sgiri.directorio.repo;

import com.sgiri.directorio.domain.CatalogoItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CatalogoItemRepository extends JpaRepository<CatalogoItem, String> {

    List<CatalogoItem> findByCatalogCode(String catalogCode);
}
