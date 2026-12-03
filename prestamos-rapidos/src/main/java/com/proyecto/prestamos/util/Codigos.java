package com.proyecto.prestamos.util;

import java.time.LocalDateTime;

/** Códigos legibles como en los prototipos: SOL-2026-0184, PRE-2026-0042, CL-000017. */
public final class Codigos {

    private Codigos() {
    }

    public static String solicitud(Long id, LocalDateTime fecha) {
        return String.format("SOL-%d-%04d", anio(fecha), id);
    }

    public static String prestamo(Long id, LocalDateTime fecha) {
        return String.format("PRE-%d-%04d", anio(fecha), id);
    }

    public static String cliente(Long id) {
        return String.format("CL-%06d", id);
    }

    public static String usuario(Long id) {
        return String.format("USR-%04d", id);
    }

    private static int anio(LocalDateTime fecha) {
        return (fecha != null ? fecha : LocalDateTime.now()).getYear();
    }
}
