package com.proyecto.prestamos.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Política de crédito (configurable en application.properties):
 *  - TOPE del préstamo según el sueldo mensual, por tramos de ingreso.
 *  - RANGO del comité: montos que puede decidir; por encima decide Gerencia (Administrador).
 *  - AUTOMATIZACIÓN: aprobación automática de montos pequeños si el ingreso alcanza el mínimo,
 *    y rechazo automático cuando el riesgo es ALTO.
 */
@Component
public class PoliticaCredito {

    /** Desde "ingresoDesde" (inclusive) se puede pedir hasta "multiplo" veces el sueldo. */
    public record Tramo(BigDecimal ingresoDesde, BigDecimal multiplo) {
    }

    public enum NivelAprobacion {
        COMITE("Comité de crédito"),
        GERENCIA("Gerencia (Administrador)");

        private final String descripcion;

        NivelAprobacion(String descripcion) {
            this.descripcion = descripcion;
        }

        public String getDescripcion() {
            return descripcion;
        }
    }

    private final BigDecimal montoMinimo;
    private final BigDecimal montoMaximo;
    private final List<Tramo> tramos;
    private final BigDecimal comiteMontoMaximo;
    private final BigDecimal autoMontoMaximo;
    private final BigDecimal autoIngresoMinimo;
    private final boolean rechazoAutomaticoRiesgoAlto;
    private final BigDecimal cuotaMaximaFraccionIngreso;
    /** Fracción del valor del aval que se puede prestar (40 % por defecto). */
    @Value("${app.prestamo.aval-fraccion:0.40}")
    private BigDecimal avalFraccion = new BigDecimal("0.40");

    public PoliticaCredito(@Value("${app.prestamo.monto-minimo}") BigDecimal montoMinimo,
                           @Value("${app.prestamo.monto-maximo}") BigDecimal montoMaximo,
                           @Value("${app.prestamo.tope-por-ingreso}") String tramosTexto,
                           @Value("${app.comite.monto-maximo}") BigDecimal comiteMontoMaximo,
                           @Value("${app.automatizacion.aprobacion.monto-maximo}") BigDecimal autoMontoMaximo,
                           @Value("${app.automatizacion.aprobacion.ingreso-minimo}") BigDecimal autoIngresoMinimo,
                           @Value("${app.automatizacion.rechazo-riesgo-alto}") boolean rechazoAutomaticoRiesgoAlto,
                           @Value("${app.prestamo.cuota-max-fraccion-ingreso}") BigDecimal cuotaMaximaFraccionIngreso) {
        this.montoMinimo = montoMinimo;
        this.montoMaximo = montoMaximo;
        this.tramos = leerTramos(tramosTexto);
        this.comiteMontoMaximo = comiteMontoMaximo.min(montoMaximo);
        this.autoMontoMaximo = autoMontoMaximo;
        this.autoIngresoMinimo = autoIngresoMinimo;
        this.rechazoAutomaticoRiesgoAlto = rechazoAutomaticoRiesgoAlto;
        this.cuotaMaximaFraccionIngreso = cuotaMaximaFraccionIngreso;
    }

    /** "0:2,1500:4,3000:6,5000:8" -> tramos ordenados por ingreso. */
    static List<Tramo> leerTramos(String texto) {
        List<Tramo> lista = new ArrayList<>();
        for (String parte : texto.split(",")) {
            String[] kv = parte.trim().split(":");
            if (kv.length != 2) {
                throw new IllegalArgumentException("app.prestamo.tope-por-ingreso mal formado: " + parte);
            }
            lista.add(new Tramo(new BigDecimal(kv[0].trim()), new BigDecimal(kv[1].trim())));
        }
        lista.sort(Comparator.comparing(Tramo::ingresoDesde));
        if (lista.isEmpty() || lista.get(0).ingresoDesde().signum() != 0) {
            throw new IllegalArgumentException("app.prestamo.tope-por-ingreso debe empezar en ingreso 0");
        }
        return List.copyOf(lista);
    }

    /** Cuántas veces su sueldo puede pedir alguien con ese ingreso mensual. */
    public BigDecimal multiploPara(BigDecimal ingreso) {
        BigDecimal multiplo = tramos.get(0).multiplo();
        for (Tramo t : tramos) {
            if (ingreso.compareTo(t.ingresoDesde()) >= 0) {
                multiplo = t.multiplo();
            }
        }
        return multiplo;
    }

    /** Monto máximo que se puede solicitar con ese sueldo (nunca supera el máximo del producto). */
    public BigDecimal topePara(BigDecimal ingreso) {
        if (ingreso == null || ingreso.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return ingreso.multiply(multiploPara(ingreso)).min(montoMaximo).setScale(2, RoundingMode.DOWN);
    }

    /** Quién decide una solicitud recomendada de ese monto. */
    public NivelAprobacion nivelAprobacion(BigDecimal monto) {
        return monto.compareTo(comiteMontoMaximo) <= 0 ? NivelAprobacion.COMITE : NivelAprobacion.GERENCIA;
    }

    /** Aprobación automática: monto pequeño y sueldo suficiente (el riesgo ALTO se rechaza antes). */
    public boolean cumpleAprobacionAutomatica(BigDecimal monto, BigDecimal ingreso) {
        return monto != null && ingreso != null
                && monto.compareTo(autoMontoMaximo) <= 0 && ingreso.compareTo(autoIngresoMinimo) >= 0;
    }

    public boolean rechazoAutomaticoRiesgoAlto() {
        return rechazoAutomaticoRiesgoAlto;
    }

    public BigDecimal getMontoMinimo() {
        return montoMinimo;
    }

    public BigDecimal getMontoMaximo() {
        return montoMaximo;
    }

    public List<Tramo> getTramos() {
        return tramos;
    }

    /** El comité decide desde el monto mínimo del producto... */
    public BigDecimal getComiteMontoMinimo() {
        return montoMinimo;
    }

    /** ...hasta este monto; por encima decide Gerencia. */
    public BigDecimal getComiteMontoMaximo() {
        return comiteMontoMaximo;
    }

    public BigDecimal getAutoMontoMaximo() {
        return autoMontoMaximo;
    }

    public BigDecimal getAutoIngresoMinimo() {
        return autoIngresoMinimo;
    }

    public BigDecimal getCuotaMaximaFraccionIngreso() {
        return cuotaMaximaFraccionIngreso;
    }

    /**
     * Motivo por el que la cuota no es aceptable para ese ingreso, o vacío si lo es.
     * Regla: la cuota mensual no puede superar la fracción configurada del ingreso (1/3 por defecto).
     */
    public Optional<String> errorCuotaSobreIngreso(BigDecimal cuotaEstimada, BigDecimal ingresoMensual) {
        if (ingresoMensual == null || ingresoMensual.signum() <= 0) {
            return Optional.empty();   // sin ingreso no hay contra qué comparar; lo exige la validación del campo
        }
        BigDecimal maxima = cuotaMaximaPara(ingresoMensual);
        if (cuotaEstimada.compareTo(maxima) <= 0) {
            return Optional.empty();
        }
        return Optional.of("La cuota mensual estimada (S/ " + cuotaEstimada + ") no puede superar S/ " + maxima + " ("
                + cuotaMaximaFraccionIngreso.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString()
                + "% de tu ingreso mensual de S/ " + ingresoMensual + "). Reduce el monto o amplía el plazo.");
    }

    /** Cuota máxima permitida para ese ingreso mensual (fracción configurable, 1/3 por defecto). */
    public BigDecimal cuotaMaximaPara(BigDecimal ingresoMensual) {
        if (ingresoMensual == null || ingresoMensual.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return ingresoMensual.multiply(cuotaMaximaFraccionIngreso).setScale(2, RoundingMode.DOWN);
    }

    /** Ingreso que se usa para evaluar: lo declarado por el factor del tipo de ingreso. */
    public BigDecimal ingresoReconocido(BigDecimal declarado, com.proyecto.prestamos.entity.enums.TipoIngreso tipo) {
        if (declarado == null) {
            return null;
        }
        var t = tipo == null ? com.proyecto.prestamos.entity.enums.TipoIngreso.DEPENDIENTE : tipo;
        return declarado.multiply(t.getFactor()).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Monto máximo con ingreso reconocido y aval: lo mayor entre el tope por ingreso y la fracción del valor
     * de los productos del aval (nunca más que el máximo del producto).
     */
    public BigDecimal topePara(BigDecimal ingresoReconocido, BigDecimal valorAval) {
        BigDecimal porIngreso = topePara(ingresoReconocido);
        if (valorAval == null || valorAval.signum() <= 0) {
            return porIngreso;
        }
        BigDecimal porAval = valorAval.multiply(avalFraccion).setScale(2, RoundingMode.DOWN).min(montoMaximo);
        return porIngreso.max(porAval);
    }

    public BigDecimal getAvalFraccion() {
        return avalFraccion;
    }
}
