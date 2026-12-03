package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.Auditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditoriaRepository extends JpaRepository<Auditoria, Long> {

    Page<Auditoria> findAllByOrderByFechaDesc(Pageable pageable);

    Page<Auditoria> findByUsuarioContainingIgnoreCaseOrderByFechaDesc(String usuario, Pageable pageable);
}
