package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.TipoDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** RF16 / RF17: la justificación es obligatoria (30 a 500 caracteres, como en el prototipo). */
public record DecisionRequest(
        @NotNull(message = "Seleccione APROBADA o RECHAZADA") TipoDecision decision,
        @NotBlank @Size(min = 30, max = 500, message = "La justificación debe tener entre 30 y 500 caracteres") String justificacion) {
}
