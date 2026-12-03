package com.proyecto.prestamos.validacion;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Filtro (saneamiento) de texto de entrada, aplicado ANTES de validar y guardar:
 *  - normaliza Unicode (NFC) y elimina caracteres de control invisibles;
 *  - elimina etiquetas HTML/script (evita XSS almacenado, p. ej. "<script>...</script>");
 *  - quita espacios al inicio/fin y colapsa espacios repetidos;
 *  - convierte el texto vacío en null (así @NotBlank / @NotNull responden correctamente).
 * Las contraseñas NO pasan por aquí: modificarlas impediría al usuario iniciar sesión.
 */
public final class FiltroTextoEntrada {

    private static final Pattern SCRIPTS = Pattern.compile("(?is)<(script|style)[^>]*>.*?</\\1\\s*>");
    private static final Pattern ETIQUETAS = Pattern.compile("(?s)<[^>]*>");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cc}\\p{Cf}&&[^\\n\\t]]");
    private static final Pattern ESPACIOS = Pattern.compile("[ \\t\\x0B\\f\\r]+");

    private FiltroTextoEntrada() {
    }

    public static String limpiar(String texto) {
        if (texto == null) {
            return null;
        }
        String t = Normalizer.normalize(texto, Normalizer.Form.NFC);
        t = SCRIPTS.matcher(t).replaceAll("");
        t = ETIQUETAS.matcher(t).replaceAll("");
        t = CONTROL.matcher(t).replaceAll("");
        t = ESPACIOS.matcher(t).replaceAll(" ");
        t = t.replaceAll(" *\\n *", "\n").trim();
        return t.isEmpty() ? null : t;
    }

    /** Campos que nunca se modifican. */
    public static boolean esCampoExcluido(String nombreCampo) {
        if (nombreCampo == null) {
            return false;
        }
        String n = nombreCampo.toLowerCase();
        return n.contains("password") || n.contains("clave") || n.contains("token");
    }
}
