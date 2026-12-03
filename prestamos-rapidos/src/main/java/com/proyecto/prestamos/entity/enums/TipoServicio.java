package com.proyecto.prestamos.entity.enums;

/** Servicio del recibo que respalda el domicilio. */
public enum TipoServicio {
    LUZ("Electricidad"),
    AGUA("Agua"),
    GAS("Gas natural");

    private final String descripcion;

    TipoServicio(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
