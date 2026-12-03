package com.proyecto.prestamos.validacion.anotaciones;

import com.proyecto.prestamos.security.dosfactores.GeneradorCodigo;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CodigoDosFactoresValidator implements ConstraintValidator<CodigoDosFactores, String> {

    @Override
    public boolean isValid(String codigo, ConstraintValidatorContext context) {
        return codigo == null || codigo.isBlank() || GeneradorCodigo.esFormatoValido(codigo);
    }
}
