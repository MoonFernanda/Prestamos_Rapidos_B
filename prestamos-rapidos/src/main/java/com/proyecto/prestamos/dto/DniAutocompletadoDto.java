package com.proyecto.prestamos.dto;

/**
 * Datos que se devuelven para autocompletar el registro. Solo nombres y apellidos:
 * nunca dirección, ubicación ni otros datos que el proveedor pudiera enviar.
 */
public record DniAutocompletadoDto(String dni, String nombres, String apellidos, String fuente) {
}
