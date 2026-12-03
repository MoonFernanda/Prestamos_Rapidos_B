package com.proyecto.prestamos.service;

import com.proyecto.prestamos.service.PasarelaPagosService.ResultadoPasarela;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pasarela SIMULADA: desembolso a cuentas peruanas en soles, referencias únicas y tasa de fallo configurable. */
class PasarelaPagosServiceTest {

    private static PasarelaPagosService pasarela(double probabilidadFallo) {
        PasarelaPagosService p = new PasarelaPagosService();
        ReflectionTestUtils.setField(p, "probabilidadFallo", probabilidadFallo);
        return p;
    }

    @Test
    void desembolsoAUnCciValidoEnSolesEsExitoso() {
        ResultadoPasarela r = pasarela(0).procesarDesembolso(new BigDecimal("4000"), "00219100123456789012", "PEN");
        assertTrue(r.exitoso());
        assertTrue(r.referencia().startsWith("DES-FAKE-"));
    }

    @Test
    void desembolsoConCciInvalidoOEnDolaresSeRechaza() {
        PasarelaPagosService p = pasarela(0);
        ResultadoPasarela cciMalo = p.procesarDesembolso(new BigDecimal("4000"), "123", "PEN");
        assertFalse(cciMalo.exitoso());
        assertTrue(cciMalo.mensaje().startsWith("CCI_INVALIDO"));
        ResultadoPasarela dolares = p.procesarDesembolso(new BigDecimal("4000"), "00219100123456789012", "USD");
        assertFalse(dolares.exitoso());
        assertTrue(dolares.mensaje().startsWith("MONEDA_NO_PERMITIDA"));
        assertFalse(p.procesarDesembolso(new BigDecimal("4000"), "77719100123456789012", "PEN").exitoso(),
                "entidad inexistente");
    }

    @Test
    void lasReferenciasDeCobroSonUnicas() {
        PasarelaPagosService p = pasarela(0);
        Set<String> referencias = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            referencias.add(p.procesarCobro(BigDecimal.TEN).referencia());
        }
        assertEquals(2000, referencias.size());
    }

    @Test
    void laTasaDeFalloObservadaSeAproximaALaConfigurada() {
        PasarelaPagosService p = pasarela(0.30);
        int fallos = 0;
        for (int i = 0; i < 20000; i++) {
            if (!p.procesarCobro(BigDecimal.TEN).exitoso()) {
                fallos++;
            }
        }
        assertEquals(0.30, fallos / 20000.0, 0.02);
        assertEquals(0, java.util.stream.IntStream.range(0, 2000)
                .filter(i -> !pasarela(0).procesarCobro(BigDecimal.TEN).exitoso()).count(), "con 0 % nunca falla");
        assertFalse(pasarela(1.0).procesarCobro(BigDecimal.TEN).exitoso(), "con 100 % siempre falla");
    }
}
