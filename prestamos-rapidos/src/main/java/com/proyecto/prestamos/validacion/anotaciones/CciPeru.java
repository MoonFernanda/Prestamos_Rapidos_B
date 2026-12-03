package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CciPeruValidator.class)
@Documented
public @interface CciPeru {
    String message() default "CCI no válido: debe tener 20 dígitos y ser de una entidad financiera peruana";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
