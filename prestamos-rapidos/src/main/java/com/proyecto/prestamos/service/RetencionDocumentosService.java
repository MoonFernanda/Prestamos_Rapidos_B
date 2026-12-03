package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.repository.DocumentoSolicitudRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Política de conservación (Ley N° 29733: los datos se conservan solo el tiempo necesario).
 * Los archivos de solicitudes RECHAZADAS se eliminan de forma segura después de
 * app.documentos.retencion-dias-rechazadas días. Se conservan los metadatos y el historial
 * de revisiones (sin contenido documental) para la trazabilidad.
 * Las solicitudes desembolsadas conservan sus documentos como parte del expediente del crédito.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetencionDocumentosService {

    private final DocumentoSolicitudRepository documentoRepository;
    private final AlmacenamientoArchivosService almacenamiento;
    private final AuditoriaService auditoria;

    @Value("${app.documentos.retencion-dias-rechazadas}")
    private int diasRechazadas;

    @Scheduled(cron = "${app.documentos.retencion-cron}")
    @Transactional
    public void aplicarPolitica() {
        LocalDateTime limite = LocalDateTime.now().minusDays(diasRechazadas);
        List<DocumentoSolicitud> vencidos = documentoRepository
                .findBySolicitudEstadoInAndSolicitudFechaActualizacionBeforeAndFechaEliminacionArchivoIsNull(
                        List.of(EstadoSolicitud.RECHAZADA), limite);
        for (DocumentoSolicitud d : vencidos) {
            almacenamiento.eliminarSeguro(d.getNombreAlmacenado());
            d.setFechaEliminacionArchivo(LocalDateTime.now());
            auditoria.registrar("sistema", "DOCUMENTO_ELIMINADO_RETENCION", "DocumentoSolicitud", d.getId(),
                    d.getTipo().getDescripcion() + " eliminado tras " + diasRechazadas + " días (solicitud rechazada)");
        }
        if (!vencidos.isEmpty()) {
            log.info("Política de conservación: {} archivo(s) eliminados", vencidos.size());
        }
    }
}
