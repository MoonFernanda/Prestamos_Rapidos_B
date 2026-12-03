package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SolicitudDto(Long id, String codigo, Long clienteId, String clienteDni, String clienteNombre,
                           BigDecimal monto, int plazoMeses, String motivo, BigDecimal ingresoDeclarado,
                           BigDecimal tea, BigDecimal cuotaEstimada, String estado,
                           LocalDateTime fechaSolicitud, LocalDateTime fechaActualizacion,
                           String nivelRiesgo, Integer puntajeRiesgo,
                           String tipoIngreso, String tipoIngresoDescripcion, BigDecimal ingresoReconocido,
                           BigDecimal valorAval, java.util.List<ProductoAvalDto> avalProductos) {
}
