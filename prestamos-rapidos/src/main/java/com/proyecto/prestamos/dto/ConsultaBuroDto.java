package com.proyecto.prestamos.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.util.List;

/** Respuesta de GET /api/buro/{dni} (RF08). Siempre marcada como simulada. */
public record ConsultaBuroDto(boolean simulado, String fuente, String aviso, String fechaProceso,
                              String dni, String nombres, int score, String nivelScore,
                              String semaforoActual, String semaforos12m, BigDecimal deudaTotal,
                              BigDecimal deudaImpaga, int creditosActivos, int diasAtraso,
                              List<BuroPeriodoJson> historialPagos,
                              @JsonIgnore String jsonOrigen) {
}
