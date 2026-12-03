package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.util.List;

/** Un cliente dentro de data/buro_credito.json. */
public record BuroRegistroJson(String dni, String nombres, Integer score, String nivelScore,
                               String semaforoActual, String semaforos12m, BigDecimal deudaTotal,
                               BigDecimal deudaImpaga, Integer creditosActivos, Integer diasAtraso,
                               List<BuroPeriodoJson> historialPagos) {
}
