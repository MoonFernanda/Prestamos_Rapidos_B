package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.validacion.anotaciones.CodigoDosFactores;
import jakarta.validation.constraints.NotBlank;

public record VerificarCodigoRequest(
        @NotBlank(message = "Falta el desafío del inicio de sesión") String desafio,
        @NotBlank(message = "Ingrese el código que le enviamos") @CodigoDosFactores String codigo) {
}
