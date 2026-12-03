package com.proyecto.prestamos.repository;

import com.proyecto.prestamos.entity.CodigoDosFactores;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CodigoDosFactoresRepository extends JpaRepository<CodigoDosFactores, Long> {

    Optional<CodigoDosFactores> findFirstByUsuarioIdAndUsadoFalseAndInvalidadoFalseOrderByFechaCreacionDesc(Long idUsuario);

    Optional<CodigoDosFactores> findFirstByUsuarioIdOrderByFechaCreacionDesc(Long idUsuario);

    long countByUsuarioIdAndFechaCreacionAfter(Long idUsuario, LocalDateTime desde);

    @Modifying
    @Query("update CodigoDosFactores c set c.invalidado = true "
            + "where c.usuario.id = :idUsuario and c.usado = false and c.invalidado = false")
    int invalidarVigentes(@Param("idUsuario") Long idUsuario);
}
