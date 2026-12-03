package com.proyecto.prestamos.entity.enums;

/**
 * Documentos de sustento de la solicitud.
 * BOLETA_PAGO respalda el ingreso declarado; RECIBO_SERVICIO (luz, agua o gas) respalda el domicilio.
 */
public enum TipoDocumento {
    BOLETA_PAGO("Boleta de pago", "Respalda el ingreso mensual declarado"),
    RECIBO_SERVICIO("Recibo de servicio (luz, agua o gas)", "Respalda el domicilio declarado");

    private final String descripcion;
    private final String finalidad;

    TipoDocumento(String descripcion, String finalidad) {
        this.descripcion = descripcion;
        this.finalidad = finalidad;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getFinalidad() {
        return finalidad;
    }
}
