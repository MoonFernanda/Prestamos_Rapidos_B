package com.proyecto.prestamos.util.verificacion;

/** Formato del DNI peruano (8 dígitos) y enmascarado para registros y auditoría. */
public final class ValidadorDni {

    private ValidadorDni() {
    }

    /** 8 dígitos; rechaza valores triviales como 00000000 o 11111111. */
    public static boolean esValido(String dni) {
        if (dni == null || !dni.matches("\\d{8}")) {
            return false;
        }
        return !dni.chars().allMatch(c -> c == dni.charAt(0));
    }

    /** "12345678" -> "****5678". Nunca se registra el DNI completo en logs. */
    public static String enmascarar(String dni) {
        if (dni == null || dni.length() < 4) {
            return "****";
        }
        return "****" + dni.substring(dni.length() - 4);
    }
}
