package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;

/** "usuario" acepta correo o DNI. */
public record LoginRequest(
        @NotBlank(message = "Ingrese su correo o DNI")
        @Pattern(regexp = "^(\\d{8}|[^\\s@]+@[^\\s@]+)$", message = "Ingrese un correo válido o un DNI de 8 dígitos") String usuario,
        @NotBlank(message = "Ingrese su contraseña") String password) {
}
