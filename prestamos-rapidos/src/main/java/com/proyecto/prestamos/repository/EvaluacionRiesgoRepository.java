package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.EvaluacionRiesgo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EvaluacionRiesgoRepository extends JpaRepository<EvaluacionRiesgo, Long> {

    Optional<EvaluacionRiesgo> findFirstBySolicitudIdOrderByFechaEvaluacionDesc(Long idSolicitud);

    List<EvaluacionRiesgo> findBySolicitudIdOrderByFechaEvaluacionDesc(Long idSolicitud);
}
