package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Producto que respalda la solicitud de un emprendedor (entrada y salida). */
public record ProductoAvalDto(
        @NotBlank(message = "Ingrese el nombre del producto") @Size(max = 80, message = "Nombre de producto: máximo 80 caracteres") String nombre,
        @NotNull(message = "Ingrese la cantidad") @Min(value = 1, message = "La cantidad mínima es 1") @Max(value = 100000, message = "Revise la cantidad") Integer cantidad,
        @NotNull(message = "Ingrese el valor unitario") @DecimalMin(value = "0.10", message = "El valor unitario debe ser mayor a 0")
        @DecimalMax(value = "1000000", message = "Revise el valor unitario") BigDecimal valorUnitario) {
}
