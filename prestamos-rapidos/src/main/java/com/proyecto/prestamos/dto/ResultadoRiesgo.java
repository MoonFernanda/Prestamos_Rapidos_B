package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.NivelRiesgo;
import com.proyecto.prestamos.entity.enums.ResultadoEvaluacion;

import java.math.BigDecimal;
import java.util.List;

/** Salida del motor de riesgo. */
public record ResultadoRiesgo(NivelRiesgo nivel, ResultadoEvaluacion resultado, int puntaje,
                              BigDecimal capacidadPago, BigDecimal ratioCuotaIngreso,
                              List<ReglaDto> reglas) {
}
