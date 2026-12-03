package com.proyecto.prestamos.dto;

/**
 * Respuesta del paso 1 del registro: los datos son válidos y se envió un código al correo.
 * La cuenta TODAVÍA NO EXISTE: se crea al verificar el código en /api/auth/registro/verificar.
 */
public record RegistroPendienteDto(boolean requiereVerificarCorreo, String registroId, String correoDestino,
                                   long codigoExpiraEnSegundos, long reenviarEnSegundos) {
}
