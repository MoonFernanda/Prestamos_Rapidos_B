package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.validacion.anotaciones.DniPeruano;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * RF23: el administrador crea/edita usuarios internos.
 * En edición, password puede ir vacío para no cambiarla.
 */
public record UsuarioRequest(
        @NotBlank @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos") @DniPeruano String dni,
        @NotBlank @Size(max = 80) String nombres,
        @NotBlank @Size(max = 80) String apellidos,
        @NotBlank @Email @Size(max = 120) String email,
        String password,
        @NotBlank(message = "Seleccione un rol") String rol,
        Boolean activo) {
}
