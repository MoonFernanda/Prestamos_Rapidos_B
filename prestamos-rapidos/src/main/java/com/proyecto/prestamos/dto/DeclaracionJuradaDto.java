package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;

/** Estado de la declaración jurada de una solicitud (aceptada = false en solicitudes anteriores). */
public record DeclaracionJuradaDto(boolean aceptada, LocalDateTime fecha, String version) {
}
