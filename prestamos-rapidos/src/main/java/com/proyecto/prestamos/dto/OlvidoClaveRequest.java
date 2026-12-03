package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Paso 1 de "olvidé mi contraseña": correo o DNI de la cuenta. */
public record OlvidoClaveRequest(
        @NotBlank(message = "Ingrese su correo o DNI")
        @Pattern(regexp = "^(\\d{8}|[^\\s@]+@[^\\s@]+)$", message = "Ingrese un correo válido o un DNI de 8 dígitos") String usuario) {
}
