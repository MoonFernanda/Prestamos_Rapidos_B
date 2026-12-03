package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** RF04 / RF05: monto > 0, plazo 1-60 meses, ingreso > 0; con consentimiento y declaración jurada. */
public record SolicitudRequest(
        @NotNull @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0") BigDecimal monto,
        @NotNull @Min(value = 1, message = "Plazo mínimo: 1 mes") @Max(value = 60, message = "Plazo máximo: 60 meses") Integer plazoMeses,
        @NotBlank(message = "Ingrese el motivo") @Size(max = 255) String motivo,
        @NotNull @DecimalMin(value = "0.01", message = "El ingreso debe ser mayor a 0") BigDecimal ingresoMensual,
        @AssertTrue(message = "Debe autorizar la consulta de su información crediticia") boolean consentimientoConsulta,
        @AssertTrue(message = "Debe aceptar la declaración jurada para enviar la solicitud") boolean declaracionJurada,
        /** Opcional: si no se envía se asume DEPENDIENTE. */
        com.proyecto.prestamos.entity.enums.TipoIngreso tipoIngreso,
        /** Productos que respaldan la solicitud (solo emprendedores). */
        @jakarta.validation.Valid @Size(max = 20, message = "Máximo 20 productos") java.util.List<ProductoAvalDto> avalProductos) {

    /** Compatibilidad: solicitud de un dependiente, sin aval. */
    public SolicitudRequest(BigDecimal monto, Integer plazoMeses, String motivo, BigDecimal ingresoMensual,
                            boolean consentimientoConsulta, boolean declaracionJurada) {
        this(monto, plazoMeses, motivo, ingresoMensual, consentimientoConsulta, declaracionJurada, null, null);
    }

    public com.proyecto.prestamos.entity.enums.TipoIngreso tipoEfectivo() {
        return tipoIngreso == null ? com.proyecto.prestamos.entity.enums.TipoIngreso.DEPENDIENTE : tipoIngreso;
    }

    public BigDecimal valorAval() {
        if (avalProductos == null) {
            return BigDecimal.ZERO;
        }
        return avalProductos.stream().filter(p -> p != null && p.cantidad() != null && p.valorUnitario() != null)
                .map(p -> p.valorUnitario().multiply(BigDecimal.valueOf(p.cantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
