package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.proyecto.prestamos.entity.enums.EstadoSolicitud;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DocumentoSolicitudRepository extends JpaRepository<DocumentoSolicitud, Long> {

    @EntityGraph(attributePaths = "verificador")
    List<DocumentoSolicitud> findBySolicitudIdOrderByTipoAsc(Long idSolicitud);

    Optional<DocumentoSolicitud> findBySolicitudIdAndTipo(Long idSolicitud, TipoDocumento tipo);

    @EntityGraph(attributePaths = {"solicitud", "solicitud.cliente", "solicitud.cliente.usuario", "verificador"})
    Optional<DocumentoSolicitud> findWithSolicitudById(Long id);

    boolean existsBySolicitudId(Long idSolicitud);

    /** Documentos de la última solicitud del cliente (estado de ingresos y domicilio). */
    @EntityGraph(attributePaths = "verificador")
    List<DocumentoSolicitud> findBySolicitudClienteIdOrderBySolicitudFechaSolicitudDescTipoAsc(Long idCliente);

    /** Candidatos a eliminación por la política de conservación. */
    List<DocumentoSolicitud> findBySolicitudEstadoInAndSolicitudFechaActualizacionBeforeAndFechaEliminacionArchivoIsNull(
            Collection<EstadoSolicitud> estados, LocalDateTime limite);
}
