package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PrestamoDto(Long id, String codigo, Long solicitudId, String codigoSolicitud,
                          String clienteNombre, String clienteDni, BigDecimal montoAprobado,
                          BigDecimal tea, int plazoMeses, BigDecimal cuotaMensual, String estado,
                          String referenciaDesembolso, LocalDateTime fechaDesembolso,
                          int cuotasPagadas, BigDecimal saldoPendiente,
                          BigDecimal proximaCuotaMonto, LocalDate proximaCuotaFecha,
                          List<CuotaDto> cuotas) {
}
