package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;

/** Resultado de una verificación de identidad, sin datos personales del proveedor. */
public record VerificacionIdentidadDto(Long id, String estado, String proveedor, boolean modoPrueba,
                                       String idOperacion, String codigoResultado, String detalle,
                                       String mensajeCliente, LocalDateTime fechaConsulta) {
}
