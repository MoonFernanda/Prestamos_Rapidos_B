package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.Pago;
import com.proyecto.prestamos.entity.enums.EstadoPago;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    @EntityGraph(attributePaths = {"cuota", "cuota.prestamo"})
    List<Pago> findByCuotaPrestamoSolicitudClienteIdOrderByFechaPagoDesc(Long idCliente);

    @EntityGraph(attributePaths = {"cuota", "cuota.prestamo"})
    List<Pago> findAllByOrderByFechaPagoDesc();

    boolean existsByCuotaIdAndEstado(Long idCuota, EstadoPago estado);

    Optional<Pago> findFirstByCuotaIdAndEstadoOrderByFechaPagoDesc(Long idCuota, EstadoPago estado);
}
