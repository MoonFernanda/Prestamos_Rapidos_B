package com.proyecto.prestamos.util.verificacion;

import com.proyecto.prestamos.entity.enums.NivelCoincidencia;

import java.util.*;

/**
 * Compara la dirección que figura en un recibo con el domicilio declarado por el cliente.
 * <p>
 * Normaliza abreviaturas peruanas frecuentes (Av., Jr., Mz., Lt., Dpto., Urb., AA.HH., etc.)
 * y separa la NUMERACIÓN (número, manzana, lote, departamento...) de las palabras.
 * Una diferencia de numeración se considera discrepancia aunque las palabras coincidan.
 * El resultado solo orienta al revisor: el sistema nunca aprueba un domicilio por sí solo.
 */
public final class ComparadorDirecciones {

    /** Resultado de la comparación: nivel, similitud de palabras (0-100) y observaciones legibles. */
    public record Resultado(NivelCoincidencia nivel, int similitud, List<String> observaciones) {
    }

    private static final Map<String, String> ABREVIATURAS = new HashMap<>();
    private static final Set<String> ETIQUETAS = Set.of(
            "manzana", "lote", "departamento", "interior", "piso", "bloque", "cuadra", "km", "numero", "edificio", "torre");
    private static final Set<String> RELLENO = Set.of(
            "de", "del", "la", "las", "los", "el", "y", "en", "con", "peru", "provincia", "departamento_region");

    static {
        String[][] pares = {
                {"av", "avenida"}, {"avda", "avenida"}, {"ave", "avenida"},
                {"jr", "jiron"}, {"jir", "jiron"},
                {"ca", "calle"}, {"cl", "calle"}, {"cll", "calle"},
                {"psje", "pasaje"}, {"pje", "pasaje"}, {"pas", "pasaje"},
                {"prol", "prolongacion"}, {"prolong", "prolongacion"},
                {"urb", "urbanizacion"}, {"res", "residencial"}, {"coop", "cooperativa"},
                {"asoc", "asociacion"}, {"sect", "sector"}, {"cdra", "cuadra"}, {"cda", "cuadra"},
                {"mz", "manzana"}, {"mza", "manzana"},
                {"lt", "lote"}, {"lte", "lote"},
                {"dpto", "departamento"}, {"dep", "departamento"}, {"depto", "departamento"}, {"dept", "departamento"},
                {"int", "interior"}, {"blq", "bloque"}, {"blk", "bloque"}, {"edif", "edificio"}, {"edf", "edificio"},
                {"nro", "numero"}, {"num", "numero"}, {"n", "numero"}, {"no", "numero"},
                {"aahh", "asentamiento humano"}, {"pp", "pueblo"}, {"jjvv", "junta vecinal"},
                {"carr", "carretera"}, {"ctra", "carretera"}, {"mlc", "malecon"}
        };
        for (String[] p : pares) {
            ABREVIATURAS.put(p[0], p[1]);
        }
    }

    private ComparadorDirecciones() {
    }

    public static Resultado comparar(String declarada, String delRecibo) {
        Partes a = descomponer(declarada);
        Partes b = descomponer(delRecibo);
        List<String> obs = new ArrayList<>();
        if (a.palabras.isEmpty() || b.palabras.isEmpty()) {
            obs.add(a.palabras.isEmpty() ? "El cliente no tiene domicilio declarado"
                    : "No se registró la dirección que figura en el recibo");
            return new Resultado(NivelCoincidencia.SIN_DATOS, 0, obs);
        }

        Set<String> comunes = new HashSet<>(a.palabras);
        comunes.retainAll(b.palabras);
        int similitud = (int) Math.round(200.0 * comunes.size() / (a.palabras.size() + b.palabras.size()));

        boolean conflicto = false;
        boolean faltante = false;
        Set<String> etiquetas = new TreeSet<>(a.identificadores.keySet());
        etiquetas.addAll(b.identificadores.keySet());
        for (String etiqueta : etiquetas) {
            String va = a.identificadores.get(etiqueta);
            String vb = b.identificadores.get(etiqueta);
            if (va != null && vb != null && !va.equals(vb)) {
                conflicto = true;
                obs.add("Distinto " + etiqueta + ": declarado " + va + ", recibo " + vb);
            } else if (va == null || vb == null) {
                faltante = true;
                obs.add((va == null ? "El domicilio declarado" : "El recibo") + " no indica " + etiqueta);
            }
        }
        // Números sueltos (p. ej. número de puerta escrito sin "N°")
        if (!a.numeros.isEmpty() && !b.numeros.isEmpty() && Collections.disjoint(a.numeros, b.numeros)) {
            conflicto = true;
            obs.add("La numeración no coincide: declarado " + a.numeros + ", recibo " + b.numeros);
        }
        Set<String> soloDeclarado = new TreeSet<>(a.palabras);
        soloDeclarado.removeAll(b.palabras);
        if (!soloDeclarado.isEmpty() && similitud < 100) {
            obs.add("Palabras del domicilio declarado que no aparecen en el recibo: " + String.join(", ", soloDeclarado));
        }

        NivelCoincidencia nivel;
        if (conflicto || similitud < 50) {
            nivel = NivelCoincidencia.NO_COINCIDE;
        } else if (similitud >= 80 && !faltante) {
            nivel = NivelCoincidencia.COINCIDE;
        } else {
            nivel = NivelCoincidencia.PARCIAL;
        }
        return new Resultado(nivel, similitud, obs);
    }

    private record Partes(Set<String> palabras, Map<String, String> identificadores, Set<String> numeros) {
    }

    private static Partes descomponer(String direccion) {
        List<String> tokens = new ArrayList<>();
        String normal = NormalizadorTexto.normalizar(direccion)
                .replaceAll("\\ba a h h\\b", "aahh").replaceAll("\\baa hh\\b", "aahh")
                .replaceAll("\\bs n\\b", "sn");
        for (String t : normal.split(" ")) {
            if (t.isEmpty()) {
                continue;
            }
            String expandido = ABREVIATURAS.getOrDefault(t, t);
            tokens.addAll(Arrays.asList(expandido.split(" ")));
        }

        Set<String> palabras = new LinkedHashSet<>();
        Map<String, String> ids = new TreeMap<>();
        Set<String> numeros = new LinkedHashSet<>();
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i);
            if (ETIQUETAS.contains(t)) {
                if (i + 1 < tokens.size() && esValor(tokens.get(i + 1))) {
                    String valor = tokens.get(++i);
                    if (t.equals("numero")) {
                        numeros.add(valor);
                    } else {
                        ids.put(t, valor);
                    }
                }
                continue;
            }
            if (t.matches("\\d+[a-z]?") || t.equals("sn")) {
                numeros.add(t);
            } else if (!RELLENO.contains(t) && t.length() > 1) {
                palabras.add(t);
            }
        }
        return new Partes(palabras, ids, numeros);
    }

    /** Valor de una etiqueta: número ("302"), letra ("b") o combinación ("b2", "12a"). */
    private static boolean esValor(String t) {
        return t.matches("[a-z]?\\d+[a-z]?") || t.matches("[a-z]") || t.equals("sn");
    }
}
