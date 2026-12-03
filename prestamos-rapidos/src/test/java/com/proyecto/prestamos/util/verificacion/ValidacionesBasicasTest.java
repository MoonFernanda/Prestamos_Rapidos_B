package com.proyecto.prestamos.util.verificacion;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ValidacionesBasicasTest {

    private static final LocalDate HOY = LocalDate.of(2026, 10, 19);

    @Test
    void dniConFormatoValidoEInvalido() {
        assertTrue(ValidadorDni.esValido("12345678"));
        assertFalse(ValidadorDni.esValido("1234567"));
        assertFalse(ValidadorDni.esValido("1234567A"));
        assertFalse(ValidadorDni.esValido("00000000"));
        assertFalse(ValidadorDni.esValido(null));
        assertEquals("****5678", ValidadorDni.enmascarar("12345678"));
    }

    @Test
    void nombresSeComparanSinTildesNiConectores() {
        assertTrue(ComparadorNombres.coinciden("Juan Carlos", "Pérez Gómez", "JUAN CARLOS", "PEREZ", "GOMEZ"));
        assertTrue(ComparadorNombres.coinciden("Rosa", "de la Cruz Ruiz", "ROSA", "DE LA CRUZ", "RUIZ"));
        assertFalse(ComparadorNombres.coinciden("Juan", "Pérez Gómez", "JUAN CARLOS", "PEREZ", "GOMEZ"));
    }

    @Test
    void reciboRecienteYVencidoSegunFechaDeEmision() {
        assertTrue(ReglasVigencia.esVigente(LocalDate.of(2026, 8, 20), HOY, 3));
        assertTrue(ReglasVigencia.esVigente(LocalDate.of(2026, 7, 19), HOY, 3));
        assertFalse(ReglasVigencia.esVigente(LocalDate.of(2026, 7, 18), HOY, 3));
        assertFalse(ReglasVigencia.esVigente(LocalDate.of(2026, 11, 1), HOY, 3), "fecha futura");
    }

    @Test
    void periodoDeBoleta() {
        assertTrue(ReglasVigencia.periodoVigente("2026-09", HOY, 3));
        assertFalse(ReglasVigencia.periodoVigente("2026-05", HOY, 3));
        assertFalse(ReglasVigencia.periodoVigente("09/2026", HOY, 3));
    }
}
