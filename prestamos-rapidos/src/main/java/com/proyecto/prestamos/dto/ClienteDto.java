package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ClienteDto(Long id, String codigo, String dni, String nombres, String apellidos,
                         String email, String celular, String direccion, String ocupacion,
                         BigDecimal ingresoMensual, boolean consentimientoDatos,
                         LocalDateTime fechaRegistro, LocalDateTime ultimoAcceso,
                         String departamento, String provincia, String distrito, String pais,
                         String bancoDesembolso, String cciEnmascarado) {
}
