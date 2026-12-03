package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.NotBlank;

public record ReenviarCodigoRequest(@NotBlank(message = "Falta el desafío del inicio de sesión") String desafio) {
}
