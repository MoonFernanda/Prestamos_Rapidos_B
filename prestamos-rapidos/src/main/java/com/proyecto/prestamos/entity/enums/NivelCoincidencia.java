package com.proyecto.prestamos.entity.enums;

/** Resultado de comparar la dirección del recibo con el domicilio declarado. Solo orienta al revisor. */
public enum NivelCoincidencia {
    COINCIDE,
    PARCIAL,
    NO_COINCIDE,
    SIN_DATOS
}
