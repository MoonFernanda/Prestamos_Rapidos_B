package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoDto(Long id, String referenciaExterna, Long cuotaId, int numeroCuota,
                      String codigoPrestamo, BigDecimal monto, String estado, String medioPago,
                      LocalDateTime fechaPago, String mensaje) {
}
