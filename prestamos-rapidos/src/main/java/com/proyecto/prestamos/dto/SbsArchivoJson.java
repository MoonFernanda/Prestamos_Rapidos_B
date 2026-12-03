package com.proyecto.prestamos.dto;

import java.util.List;

/** Estructura completa de data/reporte_sbs.json. */
public record SbsArchivoJson(String fuente, String aviso, String fechaProceso, List<SbsRegistroJson> clientes) {
}
