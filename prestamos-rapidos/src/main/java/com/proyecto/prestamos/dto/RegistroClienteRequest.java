package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.validacion.anotaciones.CorreoUnico;
import com.proyecto.prestamos.validacion.anotaciones.DepartamentoPeru;
import com.proyecto.prestamos.validacion.anotaciones.DniPeruano;
import com.proyecto.prestamos.validacion.anotaciones.DniUnico;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** RF01: registro de clientes. */
public record RegistroClienteRequest(
        @NotBlank @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos") @DniPeruano @DniUnico String dni,
        @NotBlank @Size(min = 2, max = 80) @Pattern(regexp = "^[\\p{L} '.-]+$", message = "Los nombres solo pueden contener letras") String nombres,
        @NotBlank @Size(min = 2, max = 80) @Pattern(regexp = "^[\\p{L} '.-]+$", message = "Los apellidos solo pueden contener letras") String apellidos,
        @NotBlank @Email(message = "Correo no válido") @Size(max = 120) @CorreoUnico String email,
        @NotBlank @Pattern(regexp = "9\\d{8}", message = "El celular debe tener 9 dígitos y empezar con 9") String celular,
        @NotNull @DecimalMin(value = "0.01", message = "El ingreso debe ser mayor a 0")
        @DecimalMax(value = "100000", message = "Revise el ingreso mensual (máximo S/ 100,000)") BigDecimal ingresoMensual,
        @Size(max = 200) String direccion,
        @Size(max = 100) String ocupacion,
        @NotBlank @Pattern(regexp = "^(?=.*[A-Z])(?=.*\\d).{8,}$",
                message = "Mínimo 8 caracteres, una mayúscula y un número") String password,
        @AssertTrue(message = "Debe autorizar el tratamiento de datos (Ley N° 29733)") boolean consentimientoDatos,
        // Carácter impreso después del guion del número de DNI. Opcional; no se guarda: solo se compara.
        @Pattern(regexp = "^[0-9A-Za-z]?$", message = "El dígito verificador es un solo carácter") String digitoVerificador,
        // Ubicación en el Perú
        @NotBlank(message = "Seleccione su departamento") @DepartamentoPeru String departamento,
        @NotBlank(message = "Ingrese su provincia") @Pattern(regexp = "^[\\p{L} .'-]{2,60}$", message = "Provincia: solo letras (2 a 60 caracteres)") String provincia,
        @NotBlank(message = "Ingrese su distrito") @Pattern(regexp = "^[\\p{L} .'-]{2,60}$", message = "Distrito: solo letras (2 a 60 caracteres)") String distrito) {
}
