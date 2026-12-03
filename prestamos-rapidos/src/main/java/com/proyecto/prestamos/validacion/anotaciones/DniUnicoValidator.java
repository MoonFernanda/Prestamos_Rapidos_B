package com.proyecto.prestamos.validacion.anotaciones;

import com.proyecto.prestamos.repository.UsuarioRepository;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;

/** Spring inyecta el repositorio porque el validador lo crea su ConstraintValidatorFactory. */
public class DniUnicoValidator implements ConstraintValidator<DniUnico, String> {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Override
    public boolean isValid(String dni, ConstraintValidatorContext context) {
        if (dni == null || dni.isBlank()) {
            return true;
        }
        return !usuarioRepository.existsByDni(dni.trim());
    }
}
