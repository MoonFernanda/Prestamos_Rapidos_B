package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Filtros del listado de usuarios del administrador (GET /api/admin/usuarios?...). Opcionales. */
@Getter
@Setter
public class FiltroUsuarios {

    /** Nombre, apellido, correo o DNI. */
    @Size(max = 60, message = "El texto de búsqueda admite máximo 60 caracteres")
    private String texto;

    /** ROLE_ANALISTA, ANALISTA, etc. Se valida en FiltroUsuariosValidator. */
    private String rol;

    private Boolean activo;
}
