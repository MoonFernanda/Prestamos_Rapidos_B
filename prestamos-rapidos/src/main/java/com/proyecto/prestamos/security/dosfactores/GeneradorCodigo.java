package com.proyecto.prestamos.security.dosfactores;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Código de verificación en dos pasos: 6 caracteres alfanuméricos, de los cuales 1, 2 o 3 son letras
 * y el resto dígitos, en posiciones aleatorias (p. ej. "4K82B7"). Sin caracteres especiales.
 * <p>
 * Se usan letras mayúsculas sin I ni O para no confundirlas con 1 y 0 al leer el correo.
 * Generado con SecureRandom (aleatoriedad criptográfica, no java.util.Random).
 */
public final class GeneradorCodigo {

    public static final int LONGITUD = 6;
    public static final int MIN_LETRAS = 1;
    public static final int MAX_LETRAS = 3;

    static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    static final String DIGITOS = "0123456789";

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private GeneradorCodigo() {
    }

    public static String generar() {
        return generar(ALEATORIO);
    }

    static String generar(SecureRandom aleatorio) {
        int letras = MIN_LETRAS + aleatorio.nextInt(MAX_LETRAS - MIN_LETRAS + 1);   // 1, 2 o 3
        char[] codigo = new char[LONGITUD];
        for (int i = 0; i < LONGITUD; i++) {
            codigo[i] = DIGITOS.charAt(aleatorio.nextInt(DIGITOS.length()));
        }
        // Elige "letras" posiciones distintas (barajado parcial de Fisher-Yates)
        int[] posiciones = {0, 1, 2, 3, 4, 5};
        for (int i = 0; i < letras; i++) {
            int j = i + aleatorio.nextInt(LONGITUD - i);
            int t = posiciones[i];
            posiciones[i] = posiciones[j];
            posiciones[j] = t;
            codigo[posiciones[i]] = LETRAS.charAt(aleatorio.nextInt(LETRAS.length()));
        }
        return new String(codigo);
    }

    /** Lo que escribe el usuario: sin espacios ni guiones y en mayúsculas ("4k8 2b7" -> "4K82B7"). */
    public static String normalizar(String ingresado) {
        if (ingresado == null) {
            return "";
        }
        return ingresado.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    /** true si tiene 6 caracteres A-Z/0-9 y entre 1 y 3 letras. */
    public static boolean esFormatoValido(String codigo) {
        String c = normalizar(codigo);
        if (!c.matches("[A-Z0-9]{" + LONGITUD + "}")) {
            return false;
        }
        long letras = c.chars().filter(Character::isLetter).count();
        return letras >= MIN_LETRAS && letras <= MAX_LETRAS;
    }
}
