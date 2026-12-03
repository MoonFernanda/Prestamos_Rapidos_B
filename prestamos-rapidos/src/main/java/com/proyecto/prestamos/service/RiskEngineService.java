package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.DatosEvaluacion;
import com.proyecto.prestamos.dto.ReglaDto;
import com.proyecto.prestamos.dto.ResultadoRiesgo;
import com.proyecto.prestamos.entity.enums.CalificacionSbs;
import com.proyecto.prestamos.entity.enums.NivelRiesgo;
import com.proyecto.prestamos.entity.enums.ResultadoEvaluacion;
import com.proyecto.prestamos.util.CalculadoraFinanciera;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Motor de riesgo ACADÉMICO (RF10, RF11). Reglas simples y configurables
 * en application.properties. No es un modelo financiero real.
 *
 * Cada regla da FAVORABLE, INTERMEDIO o DESFAVORABLE.
 * Nivel final:
 *   - alguna DESFAVORABLE  -> RIESGO_ALTO  (NO APTO)
 *   - alguna INTERMEDIO    -> RIESGO_MEDIO (REQUIERE REVISIÓN)
 *   - todas FAVORABLES     -> RIESGO_BAJO  (APTO)
 * Puntaje de riesgo 0-100 (informativo): suma de puntos de cada regla
 * (favorable 0, intermedio la mitad del peso, desfavorable el peso completo).
 */
@Service
public class RiskEngineService {

    private static final int PESO_CALIFICACION = 30;
    private static final int PESO_ATRASO = 25;
    private static final int PESO_RATIO = 20;
    private static final int PESO_CAPACIDAD = 15;
    private static final int PESO_SCORE = 10;

    private enum Estado { FAVORABLE, INTERMEDIO, DESFAVORABLE }

    @Value("${app.riesgo.ratio-favorable-max}")
    private int ratioFavorableMax;
    @Value("${app.riesgo.ratio-intermedio-max}")
    private int ratioIntermedioMax;
    @Value("${app.riesgo.dias-atraso-intermedio-max}")
    private int diasAtrasoIntermedioMax;
    @Value("${app.riesgo.score-favorable-min}")
    private int scoreFavorableMin;
    @Value("${app.riesgo.score-intermedio-min}")
    private int scoreIntermedioMin;
    @Value("${app.riesgo.porcentaje-ingreso-disponible}")
    private int porcentajeIngresoDisponible;
    @Value("${app.riesgo.meses-referencia-deuda}")
    private int mesesReferenciaDeuda;

    public ResultadoRiesgo evaluar(DatosEvaluacion d) {
        BigDecimal ratio = CalculadoraFinanciera.porcentaje(d.cuotaEstimada(), d.ingresoMensual());
        BigDecimal capacidad = calcularCapacidadPago(d.ingresoMensual(), d.deudaTotalSbs());
        int diasAtraso = Math.max(d.diasAtrasoSbs(), d.diasAtrasoBuro());

        List<ReglaDto> reglas = List.of(
                reglaCalificacion(d.calificacionSbs()),
                reglaDiasAtraso(diasAtraso, d.diasAtrasoSbs(), d.diasAtrasoBuro()),
                reglaRatio(ratio),
                reglaCapacidad(capacidad, d.cuotaEstimada()),
                reglaScore(d.scoreBuro()));

        int puntaje = reglas.stream().mapToInt(ReglaDto::puntosRiesgo).sum();

        NivelRiesgo nivel;
        if (reglas.stream().anyMatch(r -> r.resultado().equals(Estado.DESFAVORABLE.name()))) {
            nivel = NivelRiesgo.RIESGO_ALTO;
        } else if (reglas.stream().anyMatch(r -> r.resultado().equals(Estado.INTERMEDIO.name()))) {
            nivel = NivelRiesgo.RIESGO_MEDIO;
        } else {
            nivel = NivelRiesgo.RIESGO_BAJO;
        }
        return new ResultadoRiesgo(nivel, ResultadoEvaluacion.desdeNivel(nivel), puntaje, capacidad, ratio, reglas);
    }

    /**
     * Capacidad de pago = ingreso x % disponible - carga mensual estimada de deudas.
     * Carga mensual estimada = deuda total SBS / meses de referencia (supuesto académico).
     */
    public BigDecimal calcularCapacidadPago(BigDecimal ingreso, BigDecimal deudaTotal) {
        BigDecimal disponible = ingreso.multiply(BigDecimal.valueOf(porcentajeIngresoDisponible))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal carga = deudaTotal.divide(BigDecimal.valueOf(mesesReferenciaDeuda), 2, RoundingMode.HALF_UP);
        return disponible.subtract(carga).setScale(2, RoundingMode.HALF_UP);
    }

    // ---------------- Reglas ----------------

    private ReglaDto reglaCalificacion(CalificacionSbs cal) {
        Estado e = switch (cal) {
            case NORMAL -> Estado.FAVORABLE;
            case CPP -> Estado.INTERMEDIO;
            case DEFICIENTE, DUDOSO, PERDIDA -> Estado.DESFAVORABLE;
        };
        String explicacion = switch (e) {
            case FAVORABLE -> "El cliente tiene calificación Normal en el sistema financiero.";
            case INTERMEDIO -> "Calificación CPP: presenta problemas potenciales de pago.";
            case DESFAVORABLE -> "Calificación " + cal.getDescripcion() + ": historial de incumplimiento.";
        };
        return regla("R1", "Calificación crediticia SBS", cal.getDescripcion() + " (" + cal.getCodigo() + ")",
                "Normal = favorable · CPP = intermedio · DEF/DUD/PER = desfavorable",
                e, PESO_CALIFICACION, explicacion);
    }

    private ReglaDto reglaDiasAtraso(int dias, int diasSbs, int diasBuro) {
        Estado e = dias == 0 ? Estado.FAVORABLE
                : dias <= diasAtrasoIntermedioMax ? Estado.INTERMEDIO : Estado.DESFAVORABLE;
        String explicacion = switch (e) {
            case FAVORABLE -> "No registra días de atraso.";
            case INTERMEDIO -> "Registra " + dias + " días de atraso (hasta " + diasAtrasoIntermedioMax + " se considera intermedio).";
            case DESFAVORABLE -> "Registra " + dias + " días de atraso, más de " + diasAtrasoIntermedioMax + ".";
        };
        return regla("R2", "Días de atraso", dias + " días (SBS: " + diasSbs + ", Buró: " + diasBuro + ")",
                "0 = favorable · 1 a " + diasAtrasoIntermedioMax + " = intermedio · más de "
                        + diasAtrasoIntermedioMax + " = desfavorable",
                e, PESO_ATRASO, explicacion);
    }

    private ReglaDto reglaRatio(BigDecimal ratio) {
        Estado e = ratio.compareTo(BigDecimal.valueOf(ratioFavorableMax)) <= 0 ? Estado.FAVORABLE
                : ratio.compareTo(BigDecimal.valueOf(ratioIntermedioMax)) <= 0 ? Estado.INTERMEDIO
                : Estado.DESFAVORABLE;
        String explicacion = switch (e) {
            case FAVORABLE -> "La cuota compromete como máximo el " + ratioFavorableMax + " % del ingreso.";
            case INTERMEDIO -> "La cuota compromete entre el " + ratioFavorableMax + " % y el " + ratioIntermedioMax + " % del ingreso.";
            case DESFAVORABLE -> "La cuota compromete más del " + ratioIntermedioMax + " % del ingreso.";
        };
        return regla("R3", "Ratio cuota / ingreso", ratio.toPlainString() + " %",
                "≤ " + ratioFavorableMax + " % = favorable · ≤ " + ratioIntermedioMax
                        + " % = intermedio · > " + ratioIntermedioMax + " % = desfavorable",
                e, PESO_RATIO, explicacion);
    }

    private ReglaDto reglaCapacidad(BigDecimal capacidad, BigDecimal cuota) {
        Estado e = cuota.compareTo(capacidad) <= 0 ? Estado.FAVORABLE
                : capacidad.signum() > 0 ? Estado.INTERMEDIO : Estado.DESFAVORABLE;
        String explicacion = switch (e) {
            case FAVORABLE -> "La capacidad de pago (S/ " + capacidad + ") cubre la cuota (S/ " + cuota + ").";
            case INTERMEDIO -> "La capacidad de pago (S/ " + capacidad + ") no alcanza a cubrir la cuota (S/ " + cuota + ").";
            case DESFAVORABLE -> "El cliente no tiene capacidad de pago disponible (S/ " + capacidad + ").";
        };
        return regla("R4", "Capacidad de pago", "S/ " + capacidad + " disponible vs. cuota S/ " + cuota,
                "Cuota ≤ capacidad = favorable · capacidad > 0 pero insuficiente = intermedio · sin capacidad = desfavorable",
                e, PESO_CAPACIDAD, explicacion);
    }

    private ReglaDto reglaScore(int score) {
        Estado e = score >= scoreFavorableMin ? Estado.FAVORABLE
                : score >= scoreIntermedioMin ? Estado.INTERMEDIO : Estado.DESFAVORABLE;
        String explicacion = switch (e) {
            case FAVORABLE -> "Score del Buró igual o mayor a " + scoreFavorableMin + ".";
            case INTERMEDIO -> "Score del Buró entre " + scoreIntermedioMin + " y " + (scoreFavorableMin - 1) + ".";
            case DESFAVORABLE -> "Score del Buró menor a " + scoreIntermedioMin + ".";
        };
        return regla("R5", "Score del Buró", score + " / 1000",
                "≥ " + scoreFavorableMin + " = favorable · ≥ " + scoreIntermedioMin
                        + " = intermedio · < " + scoreIntermedioMin + " = desfavorable",
                e, PESO_SCORE, explicacion);
    }

    private ReglaDto regla(String codigo, String nombre, String valor, String criterio,
                           Estado estado, int peso, String explicacion) {
        int puntos = switch (estado) {
            case FAVORABLE -> 0;
            case INTERMEDIO -> peso / 2;
            case DESFAVORABLE -> peso;
        };
        return new ReglaDto(codigo, nombre, valor, criterio, estado.name(),
                estado == Estado.FAVORABLE, puntos, peso, explicacion);
    }
}
