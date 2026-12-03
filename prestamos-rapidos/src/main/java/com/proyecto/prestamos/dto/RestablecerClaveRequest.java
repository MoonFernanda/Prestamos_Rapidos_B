package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Paso 2: código recibido por correo y contraseña nueva (misma política que el registro). */
public record RestablecerClaveRequest(
        @NotBlank(message = "Ingrese su correo o DNI")
        @Pattern(regexp = "^(\\d{8}|[^\\s@]+@[^\\s@]+)$", message = "Ingrese un correo válido o un DNI de 8 dígitos") String usuario,
        @NotBlank(message = "Ingrese el código recibido") String codigo,
        @NotBlank @Pattern(regexp = "^(?=.*[A-Z])(?=.*\\d).{8,}$",
                message = "Mínimo 8 caracteres, una mayúscula y un número") String nuevaPassword) {
}
