package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.dto.FiltroUsuarios;
import com.proyecto.prestamos.entity.Rol;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

import java.util.Set;

@Component
public class FiltroUsuariosValidator implements Validator {

    private static final Set<String> ROLES = Set.of(Rol.CLIENTE, Rol.ANALISTA, Rol.APROBADOR, Rol.ADMIN);

    @Override
    public boolean supports(Class<?> clazz) {
        return FiltroUsuarios.class.equals(clazz);
    }

    @Override
    public void validate(Object target, Errors errors) {
        FiltroUsuarios f = (FiltroUsuarios) target;
        if (f.getRol() != null && !f.getRol().isBlank()) {
            String rol = f.getRol().trim().toUpperCase();
            if (!ROLES.contains(rol.startsWith("ROLE_") ? rol : "ROLE_" + rol)) {
                Rechazos.campo(errors, "rol", f.getRol(), "filtro.rol.invalido", "Rol no válido: " + f.getRol());
            }
        }
    }
}
