package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.RevisionDocumento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RevisionDocumentoRepository extends JpaRepository<RevisionDocumento, Long> {

    @EntityGraph(attributePaths = "revisor")
    List<RevisionDocumento> findByDocumentoIdOrderByFechaDesc(Long idDocumento);
}
