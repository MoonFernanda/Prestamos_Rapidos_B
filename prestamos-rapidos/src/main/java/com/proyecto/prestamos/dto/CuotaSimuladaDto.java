package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Fila del cronograma de una simulación (aún no es un préstamo). */
public record CuotaSimuladaDto(int numero, LocalDate fechaVencimiento, BigDecimal capital,
                               BigDecimal interes, BigDecimal cuota, BigDecimal saldo) {
}
