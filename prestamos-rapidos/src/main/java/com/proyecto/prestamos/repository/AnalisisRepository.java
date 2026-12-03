package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.Analisis;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnalisisRepository extends JpaRepository<Analisis, Long> {

    @EntityGraph(attributePaths = "analista")
    List<Analisis> findBySolicitudIdOrderByFechaDesc(Long idSolicitud);

    @EntityGraph(attributePaths = "analista")
    Optional<Analisis> findFirstBySolicitudIdOrderByFechaDesc(Long idSolicitud);
}
