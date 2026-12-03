package com.proyecto.prestamos.entity.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados de una solicitud de préstamo y transiciones permitidas (RF27).
 *
 * PENDIENTE -> EN_EVALUACION -> OBSERVADA / RECOMENDADA / NO_RECOMENDADA
 * EN_EVALUACION  -> APROBADA / RECHAZADA   (decisión AUTOMÁTICA tras evaluar el riesgo)
 * RECOMENDADA    -> APROBADA / RECHAZADA   (decisión del comité o de Gerencia, según el monto)
 * NO_RECOMENDADA -> RECHAZADA              (el comité confirma el rechazo)
 * APROBADA       -> DESEMBOLSADA           (administrador + pasarela simulada)
 */
public enum EstadoSolicitud {
    PENDIENTE,
    EN_EVALUACION,
    OBSERVADA,
    RECOMENDADA,
    NO_RECOMENDADA,
    APROBADA,
    RECHAZADA,
    DESEMBOLSADA;

    public Set<EstadoSolicitud> siguientesPermitidos() {
        return switch (this) {
            case PENDIENTE -> EnumSet.of(EN_EVALUACION);
            case EN_EVALUACION -> EnumSet.of(OBSERVADA, RECOMENDADA, NO_RECOMENDADA, APROBADA, RECHAZADA);
            case OBSERVADA -> EnumSet.of(EN_EVALUACION, RECOMENDADA, NO_RECOMENDADA);
            case RECOMENDADA -> EnumSet.of(APROBADA, RECHAZADA);
            case NO_RECOMENDADA -> EnumSet.of(RECHAZADA);
            case APROBADA -> EnumSet.of(DESEMBOLSADA);
            case RECHAZADA, DESEMBOLSADA -> EnumSet.noneOf(EstadoSolicitud.class);
        };
    }

    public boolean puedeCambiarA(EstadoSolicitud destino) {
        return siguientesPermitidos().contains(destino);
    }
}
