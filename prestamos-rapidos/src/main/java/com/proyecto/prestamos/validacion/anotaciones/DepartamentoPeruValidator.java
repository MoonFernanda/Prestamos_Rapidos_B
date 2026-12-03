package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DepartamentoPeruValidator implements ConstraintValidator<DepartamentoPeru, String> {

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext context) {
        // null / vacío lo controla @NotBlank
        return valor == null || valor.isBlank() || com.proyecto.prestamos.util.peru.UbicacionPeru.esDepartamento(valor);
    }
}
