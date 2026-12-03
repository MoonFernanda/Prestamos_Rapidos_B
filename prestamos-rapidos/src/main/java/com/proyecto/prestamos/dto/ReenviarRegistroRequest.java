package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.NotBlank;

public record ReenviarRegistroRequest(@NotBlank(message = "Falta el identificador del registro") String registroId) {
}
