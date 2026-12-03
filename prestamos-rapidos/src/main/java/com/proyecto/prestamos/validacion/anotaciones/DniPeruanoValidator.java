package com.proyecto.prestamos.validacion.anotaciones;

import com.proyecto.prestamos.util.verificacion.ValidadorDni;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DniPeruanoValidator implements ConstraintValidator<DniPeruano, String> {

    @Override
    public boolean isValid(String dni, ConstraintValidatorContext context) {
        // null lo controla @NotBlank; aquí solo el formato
        return dni == null || ValidadorDni.esValido(dni);
    }
}
