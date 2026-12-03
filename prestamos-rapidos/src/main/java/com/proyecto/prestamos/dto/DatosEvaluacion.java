package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.CalificacionSbs;

import java.math.BigDecimal;

/** Entrada del motor de riesgo. */
public record DatosEvaluacion(CalificacionSbs calificacionSbs, int diasAtrasoSbs, int diasAtrasoBuro,
                              int scoreBuro, BigDecimal deudaTotalSbs, BigDecimal ingresoMensual,
                              BigDecimal cuotaEstimada) {
}
