package com.proyecto.prestamos.entity.enums;

/**
 * Resultado de la revisión de un documento.
 * VALIDADO equivale a "aprobado"; REQUIERE_INFORMACION pide al cliente un documento
 * actualizado o una evidencia adicional.
 */
public enum EstadoDocumento {
    PENDIENTE,
    VALIDADO,
    RECHAZADO,
    REQUIERE_INFORMACION
}
