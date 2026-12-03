package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.TipoServicio;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos que figuran en el documento. Los declara el cliente al subirlo y el revisor
 * los confirma o corrige al revisarlo. Los campos nulos no modifican el valor guardado.
 */
public record DatosDocumentoRequest(
        TipoServicio tipoServicio,
        @PastOrPresent(message = "La fecha de emisión no puede ser futura") LocalDate fechaEmision,
        @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "Periodo con formato AAAA-MM") String periodo,
        @Size(max = 150) String empleador,
        @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0") BigDecimal montoDocumento,
        @Size(max = 150) String titularDocumento,
        @Size(max = 300) String direccionDocumento,
        Boolean titularEsCliente,
        @Size(max = 60) String parentescoTitular) {
}
