package com.proyecto.prestamos.dto;

/**
 * Estado del proveedor de verificación de identidad (solo Administrador): permite ver de un vistazo si está
 * configurado, si es oficial y cuántas consultas quedan en el plan. consultasRestantes es null si no hay límite.
 */
public record EstadoProveedorIdentidadDto(String proveedor, boolean disponible, boolean oficial, boolean modoPrueba,
                                          Integer consultasRestantes, int reservaManual, int reintentoLoginHoras,
                                          String ayuda) {
}
