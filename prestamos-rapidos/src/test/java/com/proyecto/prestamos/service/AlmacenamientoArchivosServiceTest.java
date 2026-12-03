package com.proyecto.prestamos.service;

import com.proyecto.prestamos.exception.DatosInvalidosException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AlmacenamientoArchivosServiceTest {

    @TempDir
    Path dir;
    private AlmacenamientoArchivosService servicio;

    @BeforeEach
    void preparar() {
        servicio = new AlmacenamientoArchivosService(dir.toString(), 1);
    }

    @Test
    void aceptaPdfYDetectaTipoPorContenido() {
        var a = servicio.validar("%PDF-1.4 contenido".getBytes(StandardCharsets.US_ASCII), "boleta.pdf", "Boleta");
        assertEquals("application/pdf", a.tipoContenido());
        assertEquals(64, a.sha256().length());
    }

    @Test
    void rechazaEjecutableRenombradoComoPdf() {
        byte[] exe = {'M', 'Z', (byte) 0x90, 0, 3, 0};
        var e = assertThrows(DatosInvalidosException.class, () -> servicio.validar(exe, "recibo.pdf", "Recibo"));
        assertEquals("DOCUMENTO_FORMATO_INVALIDO", e.getCodigo());
    }

    @Test
    void rechazaArchivoDemasiadoGrande() {
        byte[] grande = new byte[1024 * 1024 + 10];
        grande[0] = '%'; grande[1] = 'P'; grande[2] = 'D'; grande[3] = 'F'; grande[4] = '-';
        var e = assertThrows(DatosInvalidosException.class, () -> servicio.validar(grande, "x.pdf", "Boleta"));
        assertEquals("DOCUMENTO_DEMASIADO_GRANDE", e.getCodigo());
    }

    @Test
    void elNombreEnviadoNoPermiteSalirDelDirectorio() throws Exception {
        var a = servicio.validar("%PDF-1.4".getBytes(StandardCharsets.US_ASCII), "../../etc/passwd.pdf", "Boleta");
        assertEquals("passwd.pdf", a.nombreOriginal());
        String relativo = servicio.guardar(7L, a);
        assertTrue(relativo.startsWith("solicitud-7/"));
        assertTrue(Files.exists(dir.resolve(relativo)));
        servicio.eliminarSeguro(relativo);
        assertFalse(Files.exists(dir.resolve(relativo)));
    }
}
