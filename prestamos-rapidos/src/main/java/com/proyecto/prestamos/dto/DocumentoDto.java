package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Documento adjunto con sus datos y el resultado de las reglas de revisión.
 * bloqueos: impiden validarlo; alertas: el revisor debe justificar si lo valida.
 */
public record DocumentoDto(Long id, String tipo, String tipoDescripcion, String finalidad,
                           String nombreOriginal, String tipoContenido, Long tamanioBytes,
                           String estado, String observacion, String verificadoPor,
                           LocalDateTime fechaSubida, LocalDateTime fechaVerificacion,
                           String tipoServicio, LocalDate fechaEmision, String periodo, String empleador,
                           BigDecimal montoDocumento, String titularDocumento, String direccionDocumento,
                           Boolean titularEsCliente, String parentescoTitular,
                           String coincidenciaDireccion, Integer similitudDireccion,
                           boolean archivoDisponible, List<String> bloqueos, List<String> alertas) {
}
