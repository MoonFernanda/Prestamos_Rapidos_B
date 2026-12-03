package com.proyecto.prestamos.dto;

import java.math.BigDecimal;

/** Intereses de un mes: lo ya cobrado (cuotas pagadas ese mes) y lo programado (cuotas que vencen ese mes). */
public record GananciaMesDto(String mes, BigDecimal interesCobrado, BigDecimal interesProgramado) {
}
