package com.proyecto.prestamos.security.dosfactores;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeneradorCodigoTest {

    @RepeatedTest(500)
    void generaSeisCaracteresConEntreUnaYTresLetras() {
        String c = GeneradorCodigo.generar();
        assertTrue(c.matches("[A-Z0-9]{6}"), c);
        long letras = c.chars().filter(Character::isLetter).count();
        assertTrue(letras >= 1 && letras <= 3, c);
        assertFalse(c.contains("I") || c.contains("O"), "sin letras confundibles: " + c);
    }

    @Test
    void validaFormatoDelCodigoIngresado() {
        assertTrue(GeneradorCodigo.esFormatoValido("4K82B7"));
        assertTrue(GeneradorCodigo.esFormatoValido("4k8 2b7"), "minúsculas y espacios se normalizan");
        assertFalse(GeneradorCodigo.esFormatoValido("123456"), "sin letras");
        assertFalse(GeneradorCodigo.esFormatoValido("ABCD12"), "más de 3 letras");
        assertFalse(GeneradorCodigo.esFormatoValido("12#45A"), "carácter especial");
        assertFalse(GeneradorCodigo.esFormatoValido("12345"), "longitud");
    }

    @Test
    void enmascaraElCorreo() {
        assertEquals("ju**********@gmail.com", EnvioCorreoService.enmascarar("juan.perez12@gmail.com"));
    }
}
