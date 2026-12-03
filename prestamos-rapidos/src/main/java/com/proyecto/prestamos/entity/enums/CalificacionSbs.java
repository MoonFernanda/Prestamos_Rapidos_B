package com.proyecto.prestamos.entity.enums;

/**
 * Categorías de calificación del deudor usadas por la SBS
 * (Normal, Con Problemas Potenciales, Deficiente, Dudoso, Pérdida).
 * El código corto es el que aparece en los reportes (NOR, CPP, DEF, DUD, PER).
 */
public enum CalificacionSbs {
    NORMAL("NOR", "Normal"),
    CPP("CPP", "Con problemas potenciales"),
    DEFICIENTE("DEF", "Deficiente"),
    DUDOSO("DUD", "Dudoso"),
    PERDIDA("PER", "Pérdida");

    private final String codigo;
    private final String descripcion;

    CalificacionSbs(String codigo, String descripcion) {
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    /** Acepta el código corto (NOR) o el nombre completo (NORMAL). */
    public static CalificacionSbs desdeTexto(String valor) {
        if (valor == null) {
            throw new IllegalArgumentException("Calificación SBS vacía");
        }
        String v = valor.trim().toUpperCase();
        for (CalificacionSbs c : values()) {
            if (c.codigo.equals(v) || c.name().equals(v)) {
                return c;
            }
        }
        throw new IllegalArgumentException("Calificación SBS desconocida: " + valor);
    }
}
