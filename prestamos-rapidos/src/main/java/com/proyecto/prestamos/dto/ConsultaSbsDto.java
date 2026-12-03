package com.proyecto.prestamos.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Respuesta de GET /api/sbs/{dni} (RF07). Siempre marcada como simulada. */
public record ConsultaSbsDto(boolean simulado, String fuente, String aviso, String fechaProceso,
                             String dni, String nombres, String calificacion, String calificacionCodigo,
                             String calificacionDescripcion, Map<String, Integer> distribucion,
                             BigDecimal deudaTotal, int creditosActivos, int diasAtraso,
                             int numeroEntidades, List<SbsDeudaJson> detalle,
                             @JsonIgnore String jsonOrigen) {
}
