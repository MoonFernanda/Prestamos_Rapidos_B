package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.ReporteBuro;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReporteBuroRepository extends JpaRepository<ReporteBuro, Long> {

    Optional<ReporteBuro> findFirstBySolicitudIdOrderByFechaConsultaDesc(Long idSolicitud);
}
