package com.proyecto.prestamos.entity.enums;

/**
 * Estado de la verificación de identidad.
 * PENDIENTE: aún no se pudo consultar (p. ej. no hay proveedor autorizado configurado).
 * ERROR_CONSULTA: el proveedor falló (tiempo de espera, límite, credenciales); se puede reintentar.
 */
public enum EstadoIdentidad {
    PENDIENTE,
    VERIFICADO,
    RECHAZADO,
    ERROR_CONSULTA
}
