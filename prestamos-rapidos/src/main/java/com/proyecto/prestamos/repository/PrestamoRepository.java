package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.Prestamo;
import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PrestamoRepository extends JpaRepository<Prestamo, Long> {

    Optional<Prestamo> findBySolicitudId(Long idSolicitud);

    @EntityGraph(attributePaths = {"solicitud", "solicitud.cliente", "solicitud.cliente.usuario"})
    List<Prestamo> findBySolicitudClienteIdOrderByFechaCreacionDesc(Long idCliente);

    @EntityGraph(attributePaths = {"solicitud", "solicitud.cliente", "solicitud.cliente.usuario"})
    List<Prestamo> findAllByOrderByFechaCreacionDesc();

    /** Usado para reducir la TEA según préstamos previos cancelados (Cap. I). */
    long countBySolicitudClienteIdAndEstado(Long idCliente, EstadoPrestamo estado);

    long countByEstado(EstadoPrestamo estado);
}
