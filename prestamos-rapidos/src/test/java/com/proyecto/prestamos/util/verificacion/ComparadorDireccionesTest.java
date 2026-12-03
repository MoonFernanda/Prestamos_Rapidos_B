package com.proyecto.prestamos.util.verificacion;

import com.proyecto.prestamos.entity.enums.NivelCoincidencia;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ComparadorDireccionesTest {

    @ParameterizedTest(name = "{0} | {1} -> {2}")
    @CsvSource(delimiter = '|', value = {
            "Av. Javier Prado Este 1234, San Isidro | AVENIDA JAVIER PRADO ESTE NRO 1234 SAN ISIDRO LIMA | COINCIDE",
            "Mz. B Lt. 12 Urb. Los Álamos, Ate | URB LOS ALAMOS MZ B LT 12 ATE | COINCIDE",
            "AA.HH. Señor de los Milagros Mz A Lt 5, Comas | ASENTAMIENTO HUMANO SENOR DE LOS MILAGROS MZA A LTE 5 COMAS | COINCIDE",
            "Calle Las Flores 120 Int. 4, Surco | CALLE LAS FLORES 120 SANTIAGO DE SURCO | PARCIAL",
            "Jr. Huallaga 456 Dpto. 302, Cercado de Lima | JIRON HUALLAGA N° 456 DPTO 303 CERCADO DE LIMA | NO_COINCIDE",
            "Mz. B Lt. 12 Urb. Los Álamos, Ate | URB LOS ALAMOS MZ C LT 12 ATE | NO_COINCIDE",
            "Av. Arequipa 2500, Lince | JR. CUSCO 300, CERCADO | NO_COINCIDE"
    })
    void comparaDirecciones(String declarada, String recibo, NivelCoincidencia esperado) {
        assertEquals(esperado, ComparadorDirecciones.comparar(declarada, recibo).nivel());
    }

    @org.junit.jupiter.api.Test
    void sinDomicilioDeclaradoNoSePuedeComparar() {
        assertEquals(NivelCoincidencia.SIN_DATOS, ComparadorDirecciones.comparar(null, "AV ABC 123").nivel());
    }
}
