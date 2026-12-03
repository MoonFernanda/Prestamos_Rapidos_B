package com.proyecto.prestamos.validacion;

import org.springframework.core.ResolvableType;
import org.springframework.validation.Validator;
import org.springframework.web.bind.WebDataBinder;

/**
 * Registra validadores en un @InitBinder solo si soportan el objeto de ese binder.
 * (binder.addValidators lanza IllegalStateException si el validador no soporta el objeto,
 * y un controlador tiene varios binders: cuerpo JSON, filtros, variables de ruta...).
 */
public final class Validadores {

    private Validadores() {
    }

    public static void registrar(WebDataBinder binder, Validator... validadores) {
        Class<?> tipo = binder.getTarget() != null ? binder.getTarget().getClass() : resolver(binder.getTargetType());
        if (tipo == null) {
            return;
        }
        for (Validator v : validadores) {
            if (v.supports(tipo)) {
                binder.addValidators(v);
            }
        }
    }

    private static Class<?> resolver(ResolvableType tipo) {
        return tipo == null ? null : tipo.resolve();
    }
}
