package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;

public record DecisionDto(Long id, String decision, String justificacion, String aprobador,
                          LocalDateTime fecha) {
}
