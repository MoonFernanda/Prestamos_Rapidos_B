package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.DecisionComite;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DecisionComiteRepository extends JpaRepository<DecisionComite, Long> {

    @EntityGraph(attributePaths = "aprobador")
    Optional<DecisionComite> findFirstBySolicitudIdOrderByFechaDesc(Long idSolicitud);
}
