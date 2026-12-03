package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.EstadoIdentidad;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Verificación MANUAL de identidad por un analista o administrador (cuando no hay un proveedor autorizado):
 * compara el DNI físico o la ficha que presenta el cliente. resultado: VERIFICADO o RECHAZADO.
 */
public record VerificacionManualRequest(
        @NotNull(message = "Indique el resultado de la verificación") EstadoIdentidad resultado,
        @NotBlank(message = "Describa cómo verificó la identidad")
        @Size(min = 10, max = 250, message = "La observación debe tener entre 10 y 250 caracteres") String observacion) {
}
