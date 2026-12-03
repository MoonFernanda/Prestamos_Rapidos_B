package com.proyecto.prestamos.validacion.anotaciones;

import com.proyecto.prestamos.repository.UsuarioRepository;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;

public class CorreoUnicoValidator implements ConstraintValidator<CorreoUnico, String> {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Override
    public boolean isValid(String email, ConstraintValidatorContext context) {
        if (email == null || email.isBlank()) {
            return true;
        }
        return !usuarioRepository.existsByEmailIgnoreCase(email.trim());
    }
}
