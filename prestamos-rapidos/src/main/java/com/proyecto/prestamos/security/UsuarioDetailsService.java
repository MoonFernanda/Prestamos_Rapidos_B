package com.proyecto.prestamos.security;

import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Carga el usuario desde la BD. El login acepta correo o DNI;
 * el "username" interno siempre es el correo.
 */
@Service
@RequiredArgsConstructor
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        String valor = login == null ? "" : login.trim();
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(valor)
                .or(() -> usuarioRepository.findByDni(valor))
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        return User.withUsername(usuario.getEmail())
                .password(usuario.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority(usuario.getRol().getNombre())))
                .disabled(!usuario.isActivo())
                .build();
    }
}
