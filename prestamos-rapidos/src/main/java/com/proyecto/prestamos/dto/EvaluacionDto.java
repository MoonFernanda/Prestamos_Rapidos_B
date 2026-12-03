package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Resultado de la evaluación de riesgo que ve el analista (RF10, RF11). */
public record EvaluacionDto(Long id, Long solicitudId, String codigoSolicitud, String nivelRiesgo,
                            String resultado, String resultadoEtiqueta, int puntaje,
                            BigDecimal cuotaEstimada, BigDecimal capacidadPago, BigDecimal ratioCuotaIngreso,
                            int reglasCumplidas, int totalReglas, List<ReglaDto> reglas,
                            ReporteSbsResumenDto reporteSbs, ReporteBuroResumenDto reporteBuro,
                            String evaluadoPor, LocalDateTime fechaEvaluacion, String aviso) {
}
