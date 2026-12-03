package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Un cliente dentro de data/reporte_sbs.json. */
public record SbsRegistroJson(String dni, String nombres, String calificacion, Map<String, Integer> distribucion,
                              BigDecimal deudaTotal, Integer creditosActivos, Integer diasAtraso,
                              List<SbsDeudaJson> detalle) {
}
