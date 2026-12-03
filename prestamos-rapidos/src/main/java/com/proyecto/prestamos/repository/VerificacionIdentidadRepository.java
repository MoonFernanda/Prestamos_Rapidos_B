package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.VerificacionIdentidad;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VerificacionIdentidadRepository extends JpaRepository<VerificacionIdentidad, Long> {

    Optional<VerificacionIdentidad> findFirstByClienteIdOrderByFechaConsultaDesc(Long idCliente);

    List<VerificacionIdentidad> findTop10ByClienteIdOrderByFechaConsultaDesc(Long idCliente);

    /** Consultas hechas a un proveedor que probablemente consumieron cupo (excluye las que fallaron antes de llegar). */
    @org.springframework.data.jpa.repository.Query("select count(v) from VerificacionIdentidad v where v.proveedor = :proveedor "
            + "and (v.codigoResultado is null or v.codigoResultado not in :sinConsumo)")
    long contarConsultasConsumidas(@org.springframework.data.repository.query.Param("proveedor") String proveedor,
                                   @org.springframework.data.repository.query.Param("sinConsumo") java.util.Collection<String> sinConsumo);

    /** Igual que la anterior, pero solo desde una fecha (para planes con cupo MENSUAL). */
    @org.springframework.data.jpa.repository.Query("select count(v) from VerificacionIdentidad v where v.proveedor = :proveedor "
            + "and v.fechaConsulta >= :desde and (v.codigoResultado is null or v.codigoResultado not in :sinConsumo)")
    long contarConsultasConsumidasDesde(@org.springframework.data.repository.query.Param("proveedor") String proveedor,
                                        @org.springframework.data.repository.query.Param("desde") java.time.LocalDateTime desde,
                                        @org.springframework.data.repository.query.Param("sinConsumo") java.util.Collection<String> sinConsumo);
}
