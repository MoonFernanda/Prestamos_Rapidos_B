package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record CuotaDto(Long id, int numero, LocalDate fechaVencimiento, BigDecimal capital,
                       BigDecimal interes, BigDecimal cuota, BigDecimal saldoCapital,
                       String estado, LocalDateTime fechaPago, String referenciaPago) {
}
