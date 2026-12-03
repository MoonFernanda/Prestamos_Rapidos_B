package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;

public record AnalisisDto(Long id, String recomendacion, String observaciones, String analista,
                          LocalDateTime fecha) {
}
