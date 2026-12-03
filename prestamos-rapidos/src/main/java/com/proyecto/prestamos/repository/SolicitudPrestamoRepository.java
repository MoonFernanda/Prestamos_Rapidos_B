package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SolicitudPrestamoRepository extends JpaRepository<SolicitudPrestamo, Long> {

    @EntityGraph(attributePaths = {"cliente", "cliente.usuario"})
    Optional<SolicitudPrestamo> findWithClienteById(Long id);

    List<SolicitudPrestamo> findByClienteIdOrderByFechaSolicitudDesc(Long idCliente);

    List<SolicitudPrestamo> findByClienteUsuarioDniOrderByFechaSolicitudDesc(String dni);

    @EntityGraph(attributePaths = {"cliente", "cliente.usuario"})
    List<SolicitudPrestamo> findByEstadoInOrderByFechaSolicitudAsc(Collection<EstadoSolicitud> estados);

    @EntityGraph(attributePaths = {"cliente", "cliente.usuario"})
    List<SolicitudPrestamo> findAllByOrderByFechaSolicitudDesc();

    long countByEstado(EstadoSolicitud estado);
}
