package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    Optional<Usuario> findByDni(String dni);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByDni(String dni);

    long countByRolNombre(String nombreRol);

    List<Usuario> findAllByOrderByApellidosAsc();
}
