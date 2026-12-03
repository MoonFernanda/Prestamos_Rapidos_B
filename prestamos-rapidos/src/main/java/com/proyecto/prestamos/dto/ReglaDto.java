package com.proyecto.prestamos.dto;

/**
 * Una regla del motor de riesgo, con el valor observado y por qué se cumplió o no.
 * resultado: FAVORABLE | INTERMEDIO | DESFAVORABLE
 */
public record ReglaDto(String codigo, String nombre, String valorObservado, String criterio,
                       String resultado, boolean cumplida, int puntosRiesgo, int pesoMaximo,
                       String explicacion) {
}
