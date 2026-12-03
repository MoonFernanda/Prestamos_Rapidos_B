package com.proyecto.prestamos.dto;

import java.util.List;

/**
 * Estados SEPARADOS de identidad, ingresos y domicilio del cliente.
 * ingresos / domicilio: DECLARADO (solo dato declarado), EN_REVISION (documento pendiente),
 * VERIFICADO (documento validado), OBSERVADO (rechazado o se pidió información).
 */
public record EstadoVerificacionesDto(VerificacionIdentidadDto identidad, List<VerificacionIdentidadDto> historialIdentidad,
                                      String estadoIngresos, String estadoDomicilio,
                                      String domicilioDeclarado, String solicitudReferencia,
                                      Long solicitudId, List<DocumentoDto> documentos) {
}
