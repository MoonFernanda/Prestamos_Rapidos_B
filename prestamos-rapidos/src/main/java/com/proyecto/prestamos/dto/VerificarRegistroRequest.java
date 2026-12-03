package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.validacion.anotaciones.CodigoDosFactores;
import jakarta.validation.constraints.NotBlank;

/** Paso 2 del registro: el código enviado al correo. */
public record VerificarRegistroRequest(
        @NotBlank(message = "Falta el identificador del registro") String registroId,
        @NotBlank(message = "Ingrese el código que le enviamos") @CodigoDosFactores String codigo) {
}
