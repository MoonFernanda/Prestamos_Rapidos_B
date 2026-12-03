package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Reporte SBS guardado en la solicitud (RF09). */
public record ReporteSbsResumenDto(Long id, String calificacion, String calificacionDescripcion,
                                   BigDecimal deudaTotal, int creditosActivos, int diasAtraso,
                                   int numeroEntidades, boolean simulado, LocalDateTime fechaConsulta) {
}
