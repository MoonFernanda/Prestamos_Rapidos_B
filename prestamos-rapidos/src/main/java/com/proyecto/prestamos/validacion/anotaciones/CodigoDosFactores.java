package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** Código 2FA: 6 caracteres alfanuméricos con 1, 2 o 3 letras (sin caracteres especiales). */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CodigoDosFactoresValidator.class)
@Documented
public @interface CodigoDosFactores {
    String message() default "El código tiene 6 caracteres: números y entre 1 y 3 letras";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
