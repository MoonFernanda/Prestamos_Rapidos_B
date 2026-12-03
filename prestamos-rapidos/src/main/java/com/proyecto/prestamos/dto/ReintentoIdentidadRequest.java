package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.Pattern;

/** Reintento de verificación de identidad por el propio cliente. */
public record ReintentoIdentidadRequest(
        @Pattern(regexp = "^[0-9A-Za-z]?$", message = "El dígito verificador es un solo carácter") String digitoVerificador) {
}
