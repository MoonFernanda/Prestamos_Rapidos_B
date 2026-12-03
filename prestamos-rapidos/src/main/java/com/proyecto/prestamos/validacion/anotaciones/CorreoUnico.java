package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** Restricción UNIQUE de usuarios.email reflejada en la aplicación (ejemplo @UniqueEmail de clase). */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CorreoUnicoValidator.class)
@Documented
public @interface CorreoUnico {
    String message() default "El correo ya está en uso";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
