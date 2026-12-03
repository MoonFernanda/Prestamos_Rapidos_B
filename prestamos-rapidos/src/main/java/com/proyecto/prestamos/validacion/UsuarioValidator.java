package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.dto.UsuarioRequest;
import com.proyecto.prestamos.entity.Rol;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

import java.util.Set;

/**
 * Validación de usuarios internos (CREATE y UPDATE del CRUD de usuarios del administrador).
 * La contraseña es opcional en la edición, pero si se envía debe cumplir las mismas reglas.
 */
@Component
public class UsuarioValidator implements Validator {

    /** Roles existentes. Crear clientes desde aquí lo impide el servicio (se registran solos). */
    private static final Set<String> ROLES = Set.of(Rol.CLIENTE, Rol.ANALISTA, Rol.APROBADOR, Rol.ADMIN);

    @Override
    public boolean supports(Class<?> clazz) {
        return UsuarioRequest.class.equals(clazz);
    }

    @Override
    public void validate(Object target, Errors errors) {
        UsuarioRequest u = (UsuarioRequest) target;
        if (u.rol() != null && !u.rol().isBlank()) {
            String rol = u.rol().trim().toUpperCase();
            if (!ROLES.contains(rol.startsWith("ROLE_") ? rol : "ROLE_" + rol)) {
                Rechazos.campo(errors, "rol", u.rol(), "usuario.rol.invalido", "Rol no válido: " + u.rol());
            }
        }
        String clave = u.password();
        if (clave != null && !clave.isBlank()) {
            if (!clave.matches("^(?=.*[A-Z])(?=.*\\d).{8,}$")) {
                Rechazos.campo(errors, "password", null, "usuario.clave.debil",
                        "Mínimo 8 caracteres, una mayúscula y un número");
            } else {
                ReglasClave.validar(errors, "password", clave, u.dni(), u.nombres(), u.apellidos(), u.email());
            }
        }
    }
}
