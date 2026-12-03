package com.proyecto.prestamos.util.peru;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PeruTest {

    @Test
    void departamentosDelPeru() {
        assertEquals(25, UbicacionPeru.DEPARTAMENTOS.size());
        assertEquals("Áncash", UbicacionPeru.departamento("ancash").orElseThrow());
        assertEquals("Cusco", UbicacionPeru.departamento("Cuzco").orElseThrow());
        assertTrue(UbicacionPeru.esDepartamento("LIMA"));
        assertFalse(UbicacionPeru.esDepartamento("Bogotá"));
    }

    @Test
    void cciConEntidadDelBcrp() {
        assertTrue(CciPeru.esValido("002-191-001234567890-12"));
        assertEquals("BBVA", CciPeru.entidad("01103400020012345678").orElseThrow());
        assertEquals("Scotiabank", CciPeru.entidad("00900000000000000001").orElseThrow());
        assertFalse(CciPeru.esValido("0021910012345678901"), "19 dígitos");
        assertTrue(CciPeru.error("77719100123456789012").orElseThrow().contains("777"), "entidad inexistente");
        assertFalse(CciPeru.esValido("00219100000000000012"), "cuenta en ceros");
        assertEquals("002-***-********7890-**", CciPeru.enmascarar("00219100123456789012"));
    }
}
