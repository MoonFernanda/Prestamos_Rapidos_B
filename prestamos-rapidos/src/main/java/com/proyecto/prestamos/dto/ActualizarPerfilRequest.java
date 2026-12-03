package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.validacion.anotaciones.DepartamentoPeru;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** RF03: el cliente edita contacto, ingreso y ubicación (Perú); DNI y nombres no. */
public record ActualizarPerfilRequest(
        @NotBlank @Pattern(regexp = "9\\d{8}", message = "El celular debe tener 9 dígitos y empezar con 9") String celular,
        @Size(max = 200) String direccion,
        @Size(max = 100) String ocupacion,
        @NotNull @DecimalMin(value = "0.01", message = "El ingreso debe ser mayor a 0") BigDecimal ingresoMensual,
        @NotBlank(message = "Seleccione su departamento") @DepartamentoPeru String departamento,
        @NotBlank(message = "Ingrese su provincia") @Pattern(regexp = "^[\\p{L} .'-]{2,60}$", message = "Provincia: solo letras (2 a 60 caracteres)") String provincia,
        @NotBlank(message = "Ingrese su distrito") @Pattern(regexp = "^[\\p{L} .'-]{2,60}$", message = "Distrito: solo letras (2 a 60 caracteres)") String distrito) {
}
