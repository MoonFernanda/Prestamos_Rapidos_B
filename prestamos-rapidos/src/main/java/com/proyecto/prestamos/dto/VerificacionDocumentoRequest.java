package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Decisión del revisor: VALIDADO, RECHAZADO o REQUIERE_INFORMACION.
 * "datos" permite confirmar o corregir lo que figura en el documento antes de decidir.
 */
public record VerificacionDocumentoRequest(
        @NotNull(message = "Indique el resultado de la revisión") EstadoDocumento estado,
        @Size(max = 500) String observacion,
        @Valid DatosDocumentoRequest datos) {
}
