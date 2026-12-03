package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.dto.RegistroClienteRequest;
import com.proyecto.prestamos.util.verificacion.NormalizadorTexto;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

/** Reglas cruzadas del registro de clientes (operación CREATE de clientes). */
@Component
public class RegistroClienteValidator implements Validator {

    @Override
    public boolean supports(Class<?> clazz) {
        return RegistroClienteRequest.class.equals(clazz);
    }

    @Override
    public void validate(Object target, Errors errors) {
        RegistroClienteRequest r = (RegistroClienteRequest) target;
        String clave = r.password();
        if (clave != null && !clave.isBlank()) {
            ReglasClave.validar(errors, "password", clave, r.dni(), r.nombres(), r.apellidos(), r.email());
        }
        if (r.celular() != null && r.celular().matches("(\\d)\\1{8}")) {
            Rechazos.campo(errors, "celular", r.celular(), "registro.celular.repetido", "Ingrese un número de celular real");
        }
        if (r.direccion() != null && !r.direccion().isBlank()
                && NormalizadorTexto.normalizar(r.direccion()).length() < 8) {
            Rechazos.campo(errors, "direccion", r.direccion(), "registro.direccion.corta",
                    "Escriba la dirección completa (calle, número y distrito)");
        }
    }
}
