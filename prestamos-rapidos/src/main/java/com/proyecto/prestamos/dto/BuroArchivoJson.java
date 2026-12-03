package com.proyecto.prestamos.dto;

import java.util.List;

/** Estructura completa de data/buro_credito.json. */
public record BuroArchivoJson(String fuente, String aviso, String fechaProceso, List<BuroRegistroJson> clientes) {
}
