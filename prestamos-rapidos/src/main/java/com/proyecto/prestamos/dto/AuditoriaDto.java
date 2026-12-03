package com.proyecto.prestamos.dto;

import java.time.LocalDateTime;

public record AuditoriaDto(Long id, LocalDateTime fecha, String usuario, String accion,
                           String entidad, Long entidadId, String descripcion, String ip) {
}
