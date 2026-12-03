package com.proyecto.prestamos.entity.enums;

/**
 * Resultado que ve el analista. Simulación académica:
 * no representa una evaluación crediticia real.
 */
public enum ResultadoEvaluacion {
    APTO("APTO PARA CONTINUAR"),
    REQUIERE_REVISION("REQUIERE REVISIÓN DEL ANALISTA"),
    NO_APTO("NO APTO PARA CONTINUAR");

    private final String etiqueta;

    ResultadoEvaluacion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public static ResultadoEvaluacion desdeNivel(NivelRiesgo nivel) {
        return switch (nivel) {
            case RIESGO_BAJO -> APTO;
            case RIESGO_MEDIO -> REQUIERE_REVISION;
            case RIESGO_ALTO -> NO_APTO;
        };
    }
}
