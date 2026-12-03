package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;

/** Un cambio de estado en el historial de un documento. */
public record RevisionDocumentoDto(Long id, String estadoAnterior, String estadoNuevo, String motivo,
                                   String alertas, String responsable, LocalDateTime fecha) {
}
