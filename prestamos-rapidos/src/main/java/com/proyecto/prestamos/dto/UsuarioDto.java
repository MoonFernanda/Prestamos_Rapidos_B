package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;

/** Nunca incluye la contraseña (RNF10). */
public record UsuarioDto(Long id, String codigo, String dni, String nombres, String apellidos,
                         String email, String rol, boolean activo,
                         LocalDateTime ultimoAcceso, LocalDateTime fechaCreacion) {
}
