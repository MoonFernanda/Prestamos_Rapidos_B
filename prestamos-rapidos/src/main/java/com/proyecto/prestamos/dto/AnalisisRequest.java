package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.Recomendacion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** RF13 / RF14: recomendación RECOMENDAR | NO_RECOMENDAR | OBSERVAR (otro valor -> 400). */
public record AnalisisRequest(
        @NotNull(message = "Seleccione una recomendación") Recomendacion recomendacion,
        @NotBlank @Size(min = 10, max = 1000, message = "Las observaciones deben tener entre 10 y 1000 caracteres") String observaciones) {
}
