package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DepartamentoPeruValidator.class)
@Documented
public @interface DepartamentoPeru {
    String message() default "Seleccione un departamento del Perú";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
