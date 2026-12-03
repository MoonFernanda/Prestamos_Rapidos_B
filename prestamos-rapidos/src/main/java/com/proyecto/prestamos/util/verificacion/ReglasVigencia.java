package com.proyecto.prestamos.util.verificacion;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/** Vigencia de documentos calculada desde su FECHA DE EMISIÓN (no desde la fecha de carga). */
public final class ReglasVigencia {

    private ReglasVigencia() {
    }

    /** true si la emisión no es futura y tiene como máximo "maxMeses" de antigüedad respecto de "hoy". */
    public static boolean esVigente(LocalDate emision, LocalDate hoy, int maxMeses) {
        if (emision == null || emision.isAfter(hoy)) {
            return false;
        }
        return !emision.plusMonths(maxMeses).isBefore(hoy);
    }

    public static long mesesDeAntiguedad(LocalDate emision, LocalDate hoy) {
        return emision == null ? -1 : ChronoUnit.MONTHS.between(emision, hoy);
    }

    /** Periodo "AAAA-MM" de una boleta: vigente si es uno de los últimos "maxMeses" meses. */
    public static boolean periodoVigente(String periodo, LocalDate hoy, int maxMeses) {
        YearMonth p;
        try {
            p = YearMonth.parse(periodo);
        } catch (Exception e) {
            return false;
        }
        YearMonth actual = YearMonth.from(hoy);
        return !p.isAfter(actual) && !p.isBefore(actual.minusMonths(maxMeses));
    }
}
