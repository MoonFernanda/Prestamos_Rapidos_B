package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.repository.RolRepository;
import com.proyecto.prestamos.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Usuario "Sistema": firma las evaluaciones y decisiones AUTOMÁTICAS (aprobación y rechazo), para que
 * quede trazabilidad de que no las tomó una persona. Está INACTIVO y su contraseña es aleatoria:
 * nadie puede iniciar sesión con él.
 */
@Service
@RequiredArgsConstructor
public class UsuarioSistemaService {

    public static final String EMAIL = "sistema@creditoagil.local";

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public Usuario obtener() {
        return usuarioRepository.findByEmailIgnoreCase(EMAIL).orElseGet(() -> {
            Usuario u = new Usuario();
            u.setDni("00000000");
            u.setNombres("Sistema");
            u.setApellidos("Automático");
            u.setEmail(EMAIL);
            u.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
            u.setActivo(false);
            u.setRol(rolRepository.findByNombre(Rol.APROBADOR).orElseThrow());
            return usuarioRepository.save(u);
        });
    }

    public static boolean esSistema(Usuario u) {
        return u != null && EMAIL.equalsIgnoreCase(u.getEmail());
    }
}
