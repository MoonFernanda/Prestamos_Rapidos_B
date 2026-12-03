package com.proyecto.prestamos.validacion;

import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;

/**
 * Registra errores de validación de un campo.
 * Equivale a errors.rejectValue(campo, codigo, mensaje) de las diapositivas, pero sin leer el valor
 * por reflexión: los DTO del proyecto son "record" (sin getters JavaBean) y rejectValue fallaría.
 */
public final class Rechazos {

    private Rechazos() {
    }

    public static void campo(Errors errors, String campo, Object valor, String codigo, String mensaje) {
        if (errors instanceof BindingResult resultado) {
            resultado.addError(new FieldError(errors.getObjectName(), campo, valor, false,
                    new String[]{codigo}, null, mensaje));
        } else {
            errors.reject(codigo, campo + ": " + mensaje);
        }
    }
}
