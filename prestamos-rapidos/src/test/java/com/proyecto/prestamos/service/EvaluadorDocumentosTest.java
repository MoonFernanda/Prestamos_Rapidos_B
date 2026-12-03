package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.NivelCoincidencia;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.entity.enums.TipoServicio;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class EvaluadorDocumentosTest {

    private static final LocalDate HOY = LocalDate.of(2026, 10, 19);
    private final EvaluadorDocumentos evaluador = new EvaluadorDocumentos(3, 3, new BigDecimal("10"), true);

    private DocumentoSolicitud documento(TipoDocumento tipo) {
        Usuario u = new Usuario();
        u.setNombres("Juan Carlos");
        u.setApellidos("Pérez Gómez");
        Cliente c = new Cliente();
        c.setUsuario(u);
        c.setDireccion("Av. Javier Prado Este 1234, San Isidro");
        SolicitudPrestamo s = new SolicitudPrestamo();
        s.setCliente(c);
        s.setIngresoDeclarado(new BigDecimal("3000.00"));
        DocumentoSolicitud d = new DocumentoSolicitud();
        d.setSolicitud(s);
        d.setTipo(tipo);
        return d;
    }

    private DocumentoSolicitud reciboCompleto() {
        DocumentoSolicitud d = documento(TipoDocumento.RECIBO_SERVICIO);
        d.setTipoServicio(TipoServicio.LUZ);
        d.setFechaEmision(LocalDate.of(2026, 9, 25));
        d.setDireccionDocumento("AVENIDA JAVIER PRADO ESTE NRO 1234 SAN ISIDRO");
        d.setTitularDocumento("JUAN CARLOS PEREZ GOMEZ");
        return d;
    }

    @Test
    void reciboVigenteYCoincidenteNoTieneBloqueosNiAlertas() {
        var ev = evaluador.evaluar(reciboCompleto(), HOY);
        assertTrue(ev.bloqueos().isEmpty(), ev.bloqueos().toString());
        assertTrue(ev.alertas().isEmpty(), ev.alertas().toString());
        assertEquals(NivelCoincidencia.COINCIDE, ev.coincidencia());
        assertEquals(Boolean.TRUE, ev.titularEsCliente());
    }

    @Test
    void reciboVencidoQuedaBloqueadoAunqueSeHayaSubidoHoy() {
        DocumentoSolicitud d = reciboCompleto();
        d.setFechaEmision(LocalDate.of(2026, 5, 1));
        assertFalse(evaluador.evaluar(d, HOY).bloqueos().isEmpty());
    }

    @Test
    void direccionDistintaGeneraAlerta() {
        DocumentoSolicitud d = reciboCompleto();
        d.setDireccionDocumento("JR CUSCO 300 CERCADO DE LIMA");
        var ev = evaluador.evaluar(d, HOY);
        assertEquals(NivelCoincidencia.NO_COINCIDE, ev.coincidencia());
        assertFalse(ev.alertas().isEmpty());
    }

    @Test
    void reciboDeTerceroSinParentescoQuedaBloqueado() {
        DocumentoSolicitud d = reciboCompleto();
        d.setTitularDocumento("ROSA GOMEZ VDA DE PEREZ");
        d.setTitularEsCliente(false);
        assertFalse(evaluador.evaluar(d, HOY).bloqueos().isEmpty());
        d.setParentescoTitular("Madre");
        var ev = evaluador.evaluar(d, HOY);
        assertTrue(ev.bloqueos().isEmpty());
        assertTrue(ev.alertas().stream().anyMatch(a -> a.contains("tercero")));
    }

    @Test
    void boletaIncompletaQuedaBloqueada() {
        assertFalse(evaluador.evaluar(documento(TipoDocumento.BOLETA_PAGO), HOY).bloqueos().isEmpty());
    }

    @Test
    void ingresoDeclaradoMayorAlDocumentadoGeneraAlerta() {
        DocumentoSolicitud d = documento(TipoDocumento.BOLETA_PAGO);
        d.setPeriodo("2026-09");
        d.setMontoDocumento(new BigDecimal("2000.00"));
        d.setEmpleador("Empresa X");
        d.setTitularDocumento("Juan Carlos Pérez Gómez");
        var ev = evaluador.evaluar(d, HOY);
        assertTrue(ev.bloqueos().isEmpty(), ev.bloqueos().toString());
        assertTrue(ev.alertas().stream().anyMatch(a -> a.contains("supera")));
    }

    @Test
    void boletaDeOtraPersonaQuedaBloqueada() {
        DocumentoSolicitud d = documento(TipoDocumento.BOLETA_PAGO);
        d.setPeriodo("2026-09");
        d.setMontoDocumento(new BigDecimal("3000.00"));
        d.setTitularDocumento("María López Ruiz");
        assertTrue(evaluador.evaluar(d, HOY).bloqueos().stream().anyMatch(b -> b.contains("no coincide")));
    }
}
