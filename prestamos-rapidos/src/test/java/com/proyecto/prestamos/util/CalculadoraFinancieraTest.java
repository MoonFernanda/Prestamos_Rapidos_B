package com.proyecto.prestamos.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El simulador (cuota, intereses, total y cronograma) sale de una sola fuente: CalculadoraFinanciera. */
class CalculadoraFinancieraTest {

    private static final BigDecimal TEA = new BigDecimal("28.50");

    @Test
    void elCronogramaTieneUnaFilaPorMesYTerminaEnSaldoCero() {
        var filas = CalculadoraFinanciera.cronograma(new BigDecimal("3000"), TEA, 12, LocalDate.of(2026, 12, 19));
        assertEquals(12, filas.size());
        assertEquals(0, filas.get(11).saldo().signum());
        assertEquals(LocalDate.of(2026, 12, 19), filas.get(0).fechaVencimiento());
        assertEquals(LocalDate.of(2027, 11, 19), filas.get(11).fechaVencimiento());
    }

    @Test
    void elCapitalAmortizadoSumaExactamenteElMonto() {
        for (int plazo : new int[]{1, 6, 12, 36, 60}) {
            var filas = CalculadoraFinanciera.cronograma(new BigDecimal("4999.99"), TEA, plazo, LocalDate.now());
            BigDecimal capital = filas.stream().map(CalculadoraFinanciera.FilaCronograma::capital)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, new BigDecimal("4999.99").compareTo(capital), "plazo " + plazo);
        }
    }

    @Test
    void cuotaFijaYCronogramaCoinciden() {
        var cuota = CalculadoraFinanciera.cuotaFija(new BigDecimal("3000"), TEA, 12);
        var filas = CalculadoraFinanciera.cronograma(new BigDecimal("3000"), TEA, 12, LocalDate.now());
        assertEquals(0, cuota.compareTo(filas.get(0).cuota()));
        // La última cuota solo absorbe el redondeo: difiere en centavos
        assertTrue(filas.get(11).cuota().subtract(cuota).abs().compareTo(new BigDecimal("0.50")) < 0);
    }

    @Test
    void losInteresesDecrecenCuotaACuota() {
        var filas = CalculadoraFinanciera.cronograma(new BigDecimal("10000"), TEA, 24, LocalDate.now());
        for (int i = 1; i < filas.size(); i++) {
            assertTrue(filas.get(i).interes().compareTo(filas.get(i - 1).interes()) < 0);
        }
    }
}
