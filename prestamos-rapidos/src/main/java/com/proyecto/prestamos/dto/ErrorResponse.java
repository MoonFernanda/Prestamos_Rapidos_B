package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Formato único de error de la API (RNF12). */
public record ErrorResponse(String error, String codigo, List<String> detalles, LocalDateTime fecha) {

    public static ErrorResponse de(String error, String codigo) {
        return new ErrorResponse(error, codigo, List.of(), LocalDateTime.now());
    }
}
