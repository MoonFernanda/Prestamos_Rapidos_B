package com.proyecto.prestamos.dto;

import java.util.List;

/** Requisitos que la pasarela exige antes de desembolsar; "apto" solo si todos se cumplen. */
public record ValidacionDesembolsoDto(Long solicitudId, String codigoSolicitud, boolean apto, List<Requisito> requisitos) {

    public record Requisito(String codigo, String descripcion, boolean cumple, String detalle) {
    }
}
