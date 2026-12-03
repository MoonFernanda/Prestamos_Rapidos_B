package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.ReporteSbs;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReporteSbsRepository extends JpaRepository<ReporteSbs, Long> {

    Optional<ReporteSbs> findFirstBySolicitudIdOrderByFechaConsultaDesc(Long idSolicitud);
}
