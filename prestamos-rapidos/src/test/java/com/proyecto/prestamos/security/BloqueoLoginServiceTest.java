package com.proyecto.prestamos.security;

import com.proyecto.prestamos.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class BloqueoLoginServiceTest {

    @Test
    void cuentaLosIntentosRestantesYBloqueaAlLlegarAlMaximo() {
        BloqueoLoginService s = new BloqueoLoginService(3, 15);
        assertEquals(2, s.registrarFallo("ana@demo.com").intentosRestantes());
        assertEquals(1, s.registrarFallo("ANA@demo.com").intentosRestantes(), "no distingue mayúsculas");
        var ultimo = s.registrarFallo("ana@demo.com");
        assertTrue(ultimo.bloqueado());
        ApiException e = assertThrows(ApiException.class, () -> s.exigirNoBloqueado("ana@demo.com"));
        assertEquals(HttpStatus.LOCKED, e.getStatus());
        assertEquals("CUENTA_BLOQUEADA", e.getCodigo());
    }

    @Test
    void unAccesoCorrectoReiniciaElContador() {
        BloqueoLoginService s = new BloqueoLoginService(3, 15);
        s.registrarFallo("12345678");
        s.reiniciar("12345678");
        assertEquals(2, s.registrarFallo("12345678").intentosRestantes());
        assertDoesNotThrow(() -> s.exigirNoBloqueado("12345678"));
    }

    @Test
    void otraCuentaNoSeAfecta() {
        BloqueoLoginService s = new BloqueoLoginService(2, 15);
        s.registrarFallo("a@x.com");
        s.registrarFallo("a@x.com");
        assertDoesNotThrow(() -> s.exigirNoBloqueado("b@x.com"));
    }
}
