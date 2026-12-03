package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.Cliente;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    /** Búsqueda del analista por DNI; trae también el usuario. */
    @EntityGraph(attributePaths = "usuario")
    Optional<Cliente> findByUsuarioDni(String dni);

    @EntityGraph(attributePaths = "usuario")
    Optional<Cliente> findByUsuarioEmailIgnoreCase(String email);

    Optional<Cliente> findByUsuarioId(Long idUsuario);

    @EntityGraph(attributePaths = "usuario")
    Optional<Cliente> findWithUsuarioById(Long id);
}
