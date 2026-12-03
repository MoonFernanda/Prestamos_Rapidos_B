package com.proyecto.prestamos.service.identidad;

/**
 * Puerto para verificar la identidad de una persona a partir de su DNI.
 * <p>
 * RENIEC suministra datos de identidad solo a entidades con convenio y autorización previa.
 * Otros proveedores (p. ej. ApiPeruDev) usan fuentes públicas como el padrón reducido de SUNAT:
 * sirven para contrastar nombres, pero no equivalen a una verificación oficial de RENIEC.
 */
public interface ProveedorIdentidad {

    /** Nombre que se guarda en el historial y se muestra al usuario. */
    String nombre();

    /** true si los resultados NO tienen validez (proveedor de pruebas). */
    boolean esModoPrueba();

    /** true si la fuente es oficial (RENIEC con convenio). */
    default boolean esFuenteOficial() {
        return false;
    }

    /**
     * true si "no encontrado" significa que el DNI no existe. Las fuentes públicas pueden no
     * tener a todas las personas (p. ej. menores o personas sin RUC), así que para ellas es false
     * y la identidad queda PENDIENTE en lugar de RECHAZADA.
     */
    default boolean noEncontradoEsConcluyente() {
        return false;
    }

    /**
     * false si el proveedor no tiene credenciales o configuración completas: no se le consulta
     * (así el reintento automático del login no llena el historial de intentos inútiles).
     */
    default boolean disponible() {
        return true;
    }

    /** Consulta el DNI. Nunca lanza excepciones: los fallos se devuelven como Tipo.ERROR. */
    ResultadoConsultaIdentidad consultar(String dni);
}
