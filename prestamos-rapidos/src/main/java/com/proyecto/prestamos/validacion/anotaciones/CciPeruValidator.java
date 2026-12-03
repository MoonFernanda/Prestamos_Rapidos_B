package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CciPeruValidator implements ConstraintValidator<CciPeru, String> {

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext context) {
        // null / vacío lo controla @NotBlank
        return valor == null || valor.isBlank() || com.proyecto.prestamos.util.peru.CciPeru.esValido(valor);
    }
}
