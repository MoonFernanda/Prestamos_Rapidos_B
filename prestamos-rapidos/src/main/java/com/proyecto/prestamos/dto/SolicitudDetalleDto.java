package com.proyecto.prestamos.dto;

import java.util.List;

/** Expediente completo de una solicitud (revisión del analista y del comité, RF12 / RF15). */
public record SolicitudDetalleDto(SolicitudDto solicitud, ClienteDto cliente,
                                  EvaluacionDto evaluacion, List<AnalisisDto> analisis,
                                  DecisionDto decision, PrestamoDto prestamo,
                                  List<DocumentoDto> documentos,
                                  DeclaracionJuradaDto declaracionJurada,
                                  List<String> accionesPermitidas) {
}
