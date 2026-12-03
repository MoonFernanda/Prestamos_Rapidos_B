package com.proyecto.prestamos.entity.enums;

import java.math.BigDecimal;

/**
 * Cómo gana dinero el solicitante. El sistema NO usa el ingreso declarado tal cual: usa el
 * "ingreso reconocido" = ingreso declarado x factor, porque un ingreso informal u ocasional es menos
 * estable que un sueldo en planilla.
 */
public enum TipoIngreso {
    DEPENDIENTE("Sueldo en planilla", "1.00"),
    CACHUELOS("Cachuelos / ingresos ocasionales", "0.70"),
    EMPRENDEDOR("Emprendedor con negocio propio", "0.80");

    private final String descripcion;
    private final BigDecimal factor;

    TipoIngreso(String descripcion, String factor) {
        this.descripcion = descripcion;
        this.factor = new BigDecimal(factor);
    }

    public String getDescripcion() {
        return descripcion;
    }

    /** Porción del ingreso declarado que la política reconoce. */
    public BigDecimal getFactor() {
        return factor;
    }

    public boolean esFormal() {
        return this == DEPENDIENTE;
    }
}
