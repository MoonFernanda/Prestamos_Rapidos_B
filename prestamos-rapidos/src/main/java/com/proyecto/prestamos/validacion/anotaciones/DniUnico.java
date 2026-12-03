package com.proyecto.prestamos.validacion.anotaciones;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * Restricción UNIQUE de usuarios.dni reflejada en la aplicación (antes de intentar guardar),
 * igual que el ejemplo @UniqueEmail de clase. La base de datos mantiene su UNIQUE como respaldo.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DniUnicoValidator.class)
@Documented
public @interface DniUnico {
    String message() default "Ya existe una cuenta registrada con este DNI";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
