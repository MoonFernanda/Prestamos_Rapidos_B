package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Reporte del Buró guardado en la solicitud (RF09). */
public record ReporteBuroResumenDto(Long id, int score, String nivelScore, String semaforoActual,
                                    BigDecimal deudaTotal, BigDecimal deudaImpaga, int creditosActivos,
                                    int diasAtraso, boolean simulado, LocalDateTime fechaConsulta) {
}
