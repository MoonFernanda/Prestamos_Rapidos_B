package com.proyecto.prestamos.util.verificacion;

import java.text.Normalizer;
import java.util.Locale;

/** Normaliza texto para comparaciones: minúsculas, sin tildes ni signos, espacios simples. */
public final class NormalizadorTexto {

    private NormalizadorTexto() {
    }

    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String t = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        t = t.toLowerCase(Locale.ROOT)
                .replace("n°", " numero ").replace("nº", " numero ").replace("#", " numero ")
                .replaceAll("[^a-z0-9]+", " ");
        return t.trim().replaceAll("\\s+", " ");
    }
}
