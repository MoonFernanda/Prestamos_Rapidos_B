package com.proyecto.prestamos.dto;

/**
 * Respuesta del paso 1 del login cuando la verificación en dos pasos está activa:
 * la contraseña fue correcta y se envió un código al correo. "desafio" es un token temporal
 * (10 min) que solo sirve para /api/auth/2fa/verificar y /api/auth/2fa/reenviar.
 */
public record DesafioDosFactoresDto(boolean requiereSegundoFactor, String desafio, String correoDestino,
                                    long codigoExpiraEnSegundos, long reenviarEnSegundos) {
}
