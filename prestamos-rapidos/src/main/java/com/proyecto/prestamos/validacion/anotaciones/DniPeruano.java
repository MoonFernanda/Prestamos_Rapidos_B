package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** DNI peruano: 8 dígitos y no trivial (rechaza 00000000, 11111111...). */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DniPeruanoValidator.class)
@Documented
public @interface DniPeruano {
    String message() default "El DNI debe tener 8 dígitos válidos";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
