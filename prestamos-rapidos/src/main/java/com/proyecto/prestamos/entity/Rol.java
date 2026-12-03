package com.proyecto.prestamos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Catálogo de roles (RF24). Los nombres siguen la convención de Spring Security:
 * ROLE_CLIENTE, ROLE_ANALISTA, ROLE_APROBADOR, ROLE_ADMIN.
 */
@Entity
@Table(name = "roles")
@Getter
@Setter
@NoArgsConstructor
public class Rol {

    public static final String CLIENTE = "ROLE_CLIENTE";
    public static final String ANALISTA = "ROLE_ANALISTA";
    public static final String APROBADOR = "ROLE_APROBADOR";
    public static final String ADMIN = "ROLE_ADMIN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_rol")
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String nombre;

    @Column(length = 150)
    private String descripcion;

    public Rol(String nombre, String descripcion) {
        this.nombre = nombre;
        this.descripcion = descripcion;
    }
}
