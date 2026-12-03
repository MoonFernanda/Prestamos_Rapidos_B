package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.Cuota;
import com.proyecto.prestamos.entity.enums.EstadoCuota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CuotaRepository extends JpaRepository<Cuota, Long> {

    List<Cuota> findByPrestamoIdOrderByNumeroAsc(Long idPrestamo);

    Optional<Cuota> findFirstByPrestamoIdAndEstadoNotOrderByNumeroAsc(Long idPrestamo, EstadoCuota estado);

    long countByPrestamoIdAndEstado(Long idPrestamo, EstadoCuota estado);

    long countByPrestamoIdAndEstadoNot(Long idPrestamo, EstadoCuota estado);
}
