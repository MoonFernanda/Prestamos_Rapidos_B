package com.proyecto.prestamos.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Cálculos financieros académicos: TEA -> TEM y cuota fija (sistema francés).
 * No incluye seguros ni comisiones: es una simulación.
 */
public final class CalculadoraFinanciera {

    private CalculadoraFinanciera() {
    }

    public record FilaCronograma(int numero, LocalDate fechaVencimiento, BigDecimal capital,
                                 BigDecimal interes, BigDecimal cuota, BigDecimal saldo) {
    }

    /** TEM = (1 + TEA)^(1/12) - 1. La TEA llega en porcentaje (28.50). */
    public static double tasaMensual(BigDecimal teaPorcentaje) {
        double tea = teaPorcentaje.doubleValue() / 100.0;
        return Math.pow(1 + tea, 1.0 / 12.0) - 1;
    }

    /** Cuota = P * i / (1 - (1 + i)^-n). */
    public static BigDecimal cuotaFija(BigDecimal monto, BigDecimal teaPorcentaje, int plazoMeses) {
        double i = tasaMensual(teaPorcentaje);
        double p = monto.doubleValue();
        double cuota = (i == 0) ? p / plazoMeses : p * i / (1 - Math.pow(1 + i, -plazoMeses));
        return BigDecimal.valueOf(cuota).setScale(2, RoundingMode.HALF_UP);
    }

    public static List<FilaCronograma> cronograma(BigDecimal monto, BigDecimal teaPorcentaje,
                                                  int plazoMeses, LocalDate primerVencimiento) {
        BigDecimal tem = BigDecimal.valueOf(tasaMensual(teaPorcentaje));
        BigDecimal cuota = cuotaFija(monto, teaPorcentaje, plazoMeses);
        BigDecimal saldo = monto.setScale(2, RoundingMode.HALF_UP);
        List<FilaCronograma> filas = new ArrayList<>();

        for (int n = 1; n <= plazoMeses; n++) {
            BigDecimal interes = saldo.multiply(tem).setScale(2, RoundingMode.HALF_UP);
            BigDecimal capital;
            BigDecimal cuotaFila;
            if (n == plazoMeses) {
                // Última cuota: ajusta el redondeo para dejar saldo 0
                capital = saldo;
                cuotaFila = capital.add(interes);
            } else {
                capital = cuota.subtract(interes);
                cuotaFila = cuota;
            }
            saldo = saldo.subtract(capital).max(BigDecimal.ZERO);
            filas.add(new FilaCronograma(n, primerVencimiento.plusMonths(n - 1L),
                    capital, interes, cuotaFila, saldo));
        }
        return filas;
    }

    public static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        if (total == null || total.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return parte.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP);
    }
}
