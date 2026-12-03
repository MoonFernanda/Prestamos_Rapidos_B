package com.proyecto.prestamos.util.peru;

import com.proyecto.prestamos.util.verificacion.NormalizadorTexto;

import java.util.List;
import java.util.Optional;

/**
 * Los 25 departamentos del Perú (24 departamentos + Provincia Constitucional del Callao), como en el
 * ubigeo del INEI. Se comparan sin tildes ni mayúsculas ("ancash" = "Áncash").
 */
public final class UbicacionPeru {

    public static final String PAIS = "PE";

    public static final List<String> DEPARTAMENTOS = List.of(
            "Amazonas", "Áncash", "Apurímac", "Arequipa", "Ayacucho", "Cajamarca", "Callao", "Cusco",
            "Huancavelica", "Huánuco", "Ica", "Junín", "La Libertad", "Lambayeque", "Lima", "Loreto",
            "Madre de Dios", "Moquegua", "Pasco", "Piura", "Puno", "San Martín", "Tacna", "Tumbes", "Ucayali");

    private UbicacionPeru() {
    }

    /** Nombre oficial del departamento (con tildes) o vacío si no es un departamento del Perú. */
    public static Optional<String> departamento(String texto) {
        String n = NormalizadorTexto.normalizar(texto);
        if (n.equals("cuzco")) {
            n = "cusco";
        }
        String buscado = n;
        return DEPARTAMENTOS.stream().filter(d -> NormalizadorTexto.normalizar(d).equals(buscado)).findFirst();
    }

    public static boolean esDepartamento(String texto) {
        return departamento(texto).isPresent();
    }

    /** Provincia o distrito: letras, espacios y signos simples; 2 a 60 caracteres. */
    public static boolean esNombreLugar(String texto) {
        return texto != null && texto.trim().matches("[\\p{L} .'-]{2,60}");
    }
}
