package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado económico del negocio (simulado). La ganancia bruta son los INTERESES; no incluye costos operativos,
 * mora ni provisiones, porque el sistema es un prototipo académico.
 */
public record GananciasDto(
        int prestamos,
        BigDecimal capitalDesembolsado,
        BigDecimal capitalRecuperado,
        BigDecimal capitalPorRecuperar,
        BigDecimal interesesCobrados,
        BigDecimal interesesPorCobrar,
        BigDecimal interesesVencidos,
        BigDecimal gananciaProyectada,
        BigDecimal rentabilidadPorcentaje,
        BigDecimal tasaRecuperacionPorcentaje,
        List<GananciaMesDto> porMes) {
}
