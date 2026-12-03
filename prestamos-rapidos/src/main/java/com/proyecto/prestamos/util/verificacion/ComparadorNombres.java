package com.proyecto.prestamos.util.verificacion;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Compara el nombre declarado por el cliente con el devuelto por el proveedor de identidad.
 * Exige que coincidan todas las palabras del nombre oficial (sin tildes ni mayúsculas),
 * para no aprobar coincidencias parciales.
 */
public final class ComparadorNombres {

    private ComparadorNombres() {
    }

    public static boolean coinciden(String nombresDeclarados, String apellidosDeclarados,
                                    String nombresOficiales, String apellidoPaterno, String apellidoMaterno) {
        Set<String> declarado = palabras(nombresDeclarados + " " + apellidosDeclarados);
        Set<String> oficial = palabras(nombresOficiales + " " + apellidoPaterno + " "
                + (apellidoMaterno == null ? "" : apellidoMaterno));
        return !oficial.isEmpty() && declarado.equals(oficial);
    }

    private static Set<String> palabras(String texto) {
        String n = NormalizadorTexto.normalizar(texto);
        Set<String> r = new HashSet<>(Arrays.asList(n.split(" ")));
        r.remove("");
        r.remove("null");
        // Conectores frecuentes en apellidos compuestos ("de la Cruz")
        r.removeAll(Set.of("de", "del", "la", "las", "los", "y"));
        return r;
    }
}
