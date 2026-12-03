package com.proyecto.prestamos.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PoliticaCreditoTest {

    private final PoliticaCredito p = new PoliticaCredito(new BigDecimal("300"), new BigDecimal("50000"),
            "0:2,1500:4,3000:6,5000:8", new BigDecimal("20000"), new BigDecimal("500"), new BigDecimal("1500"), true,
            new BigDecimal("0.3333"));

    /** Regla vigente del producto (application.properties): el tope es siempre el doble del sueldo, sin tramos. */
    private final PoliticaCredito pFlatX2 = new PoliticaCredito(new BigDecimal("300"), new BigDecimal("50000"),
            "0:2", new BigDecimal("20000"), new BigDecimal("500"), new BigDecimal("1500"), true,
            new BigDecimal("0.3333"));

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    @Test
    void topeSegunElSueldoPorTramos() {
        assertEquals(0, p.topePara(n("1000")).compareTo(n("2000")));
        assertEquals(0, p.topePara(n("1500")).compareTo(n("6000")));
        assertEquals(0, p.topePara(n("3000")).compareTo(n("18000")));
        assertEquals(0, p.topePara(n("5000")).compareTo(n("40000")));
        assertEquals(0, p.topePara(n("9000")).compareTo(n("50000")), "nunca supera el máximo del producto");
    }

    @Test
    void rangoDelComite() {
        assertEquals(PoliticaCredito.NivelAprobacion.COMITE, p.nivelAprobacion(n("20000")));
        assertEquals(PoliticaCredito.NivelAprobacion.GERENCIA, p.nivelAprobacion(n("20000.01")));
    }

    @Test
    void aprobacionAutomaticaSoloConSueldoMinimo() {
        assertTrue(p.cumpleAprobacionAutomatica(n("500"), n("1500")));
        assertFalse(p.cumpleAprobacionAutomatica(n("500"), n("1499.99")));
        assertFalse(p.cumpleAprobacionAutomatica(n("500.01"), n("5000")));
    }

    @Test
    void topePlanoElDobleDelSueldoSinImportarElMonto() {
        assertEquals(0, pFlatX2.topePara(n("800")).compareTo(n("1600")));
        assertEquals(0, pFlatX2.topePara(n("5000")).compareTo(n("10000")));
        assertEquals(0, pFlatX2.topePara(n("30000")).compareTo(n("50000")), "nunca supera el máximo del producto");
    }

    @Test
    void laCuotaNoPuedeSuperarUnTercioDelIngreso() {
        // 3000 en 3 meses con S/ 1,500 de sueldo: la cuota (~1,042) supera el máximo de 499.95
        BigDecimal cuota = com.proyecto.prestamos.util.CalculadoraFinanciera.cuotaFija(n("3000"), n("28.50"), 3);
        var error = p.errorCuotaSobreIngreso(cuota, n("1500"));
        assertTrue(error.isPresent());
        assertTrue(error.get().contains("499.95") && error.get().contains("33.33%"));
        // ampliando el plazo a 12 meses la cuota baja y se acepta
        assertTrue(p.errorCuotaSobreIngreso(
                com.proyecto.prestamos.util.CalculadoraFinanciera.cuotaFija(n("3000"), n("28.50"), 12), n("1500")).isEmpty());
    }

    @Test
    void laCuotaIgualAlMaximoPasaYUnCentavoMasNo() {
        BigDecimal maxima = p.cuotaMaximaPara(n("3000"));
        assertTrue(p.errorCuotaSobreIngreso(maxima, n("3000")).isEmpty());
        assertTrue(p.errorCuotaSobreIngreso(maxima.add(n("0.01")), n("3000")).isPresent());
    }

    @Test
    void conLaFraccionDeLaMitadElLimiteEsMasAmplio() {
        PoliticaCredito mitad = new PoliticaCredito(n("300"), n("50000"), "0:2", n("20000"), n("500"), n("1500"), true, n("0.5"));
        assertEquals(0, mitad.cuotaMaximaPara(n("1500")).compareTo(n("750.00")));
        assertEquals(0, p.cuotaMaximaPara(n("1500")).compareTo(n("499.95")));
    }

    @Test
    void cuotaMaximaSegunElIngreso() {
        // 1/3 del ingreso (redondeado hacia abajo)
        assertEquals(0, p.cuotaMaximaPara(n("3000")).compareTo(n("999.90")));
        assertEquals(0, p.cuotaMaximaPara(n("1500")).compareTo(n("499.95")));
        assertEquals(0, p.cuotaMaximaPara(n("0")).compareTo(n("0.00")));
    }

    @Test
    void ingresoReconocidoSegunTipoDeIngreso() {
        assertEquals(0, pFlatX2.ingresoReconocido(n("2000"), com.proyecto.prestamos.entity.enums.TipoIngreso.DEPENDIENTE).compareTo(n("2000")));
        assertEquals(0, pFlatX2.ingresoReconocido(n("2000"), com.proyecto.prestamos.entity.enums.TipoIngreso.CACHUELOS).compareTo(n("1400")));
        assertEquals(0, pFlatX2.ingresoReconocido(n("2000"), com.proyecto.prestamos.entity.enums.TipoIngreso.EMPRENDEDOR).compareTo(n("1600")));
        assertEquals(0, pFlatX2.ingresoReconocido(n("2000"), null).compareTo(n("2000")), "sin tipo se trata como dependiente");
    }

    @Test
    void elAvalDeProductosAmpliaElTopeSoloSiEsMayor() {
        // reconocido 1200 -> tope por ingreso 2400; aval 10000 x 40 % = 4000
        assertEquals(0, pFlatX2.topePara(n("1200"), n("10000")).compareTo(n("4000")));
        // aval pequeño: manda el tope por ingreso
        assertEquals(0, pFlatX2.topePara(n("1200"), n("1000")).compareTo(n("2400")));
        assertEquals(0, pFlatX2.topePara(n("1200"), null).compareTo(n("2400")));
        // nunca supera el máximo del producto
        assertEquals(0, pFlatX2.topePara(n("1200"), n("500000")).compareTo(n("50000")));
    }
}
