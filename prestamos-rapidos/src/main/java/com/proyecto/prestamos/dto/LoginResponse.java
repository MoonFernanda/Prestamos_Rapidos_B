package com.proyecto.prestamos.dto;

public record LoginResponse(String token, String tipo, long expiraEnSegundos,
                            String rutaInicio, UsuarioDto usuario) {
}
