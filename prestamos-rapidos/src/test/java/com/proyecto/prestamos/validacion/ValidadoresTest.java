package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.dto.*;
import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import com.proyecto.prestamos.service.PoliticaCredito;
import com.proyecto.prestamos.entity.enums.TipoServicio;
import org.junit.jupiter.api.Test;
import org.springframework.validation.MapBindingResult;
import org.springframework.validation.Validator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Spring Validator: reglas que relacionan varios campos (create, update y read con filtros). */
class ValidadoresTest {

    private final PoliticaCredito politica = new PoliticaCredito(new BigDecimal("300"), new BigDecimal("50000"),
            "0:2,1500:4,3000:6,5000:8", new BigDecimal("20000"), new BigDecimal("500"), new BigDecimal("1500"), true,
            new BigDecimal("0.3333"));
    private final SolicitudValidator solicitud = new SolicitudValidator(politica, new BigDecimal("1000"), 12);

    private static Set<String> camposConError(Validator v, Object objeto) {
        assertTrue(v.supports(objeto.getClass()));
        MapBindingResult errores = new MapBindingResult(new HashMap<>(), "objeto");
        v.validate(objeto, errores);
        return errores.getFieldErrors().stream().map(e -> e.getField()).collect(Collectors.toSet());
    }

    @Test
    void solicitudValidaNoTieneErrores() {
        assertTrue(camposConError(solicitud,
                new SolicitudRequest(new BigDecimal("4000"), 12, "Compra de equipo", new BigDecimal("3000"), true, true)).isEmpty());
    }

    @Test
    void solicitudFueraDeRangoOSobreElTopeSegunSueldo() {
        assertTrue(camposConError(solicitud,
                new SolicitudRequest(new BigDecimal("100"), 6, "Gastos varios", new BigDecimal("3000"), true, true)).contains("monto"));
        assertTrue(camposConError(solicitud,
                new SolicitudRequest(new BigDecimal("40000"), 24, "Negocio propio", new BigDecimal("2000"), true, true)).contains("monto"));
    }

    @Test
    void montoMenorNoAdmitePlazoLargo() {
        assertTrue(camposConError(solicitud,
                new SolicitudRequest(new BigDecimal("800"), 24, "Gastos varios", new BigDecimal("2000"), true, true)).contains("plazoMeses"));
    }

    @Test
    void claveNoPuedeContenerDatosPersonales() {
        var v = new RegistroClienteValidator();
        assertTrue(camposConError(v, new RegistroClienteRequest("12345678", "Juan", "Pérez", "juan@demo.com", "987654321",
                new BigDecimal("3000"), null, null, "Clave12345678", true, null, "Lima", "Lima", "San Isidro")).contains("password"));
        assertTrue(camposConError(v, new RegistroClienteRequest("12345678", "Juan Carlos", "Pérez Gómez", "juan@demo.com",
                "987654321", new BigDecimal("3000"), null, null, "Carlos2026", true, null, "Lima", "Lima", "San Isidro")).contains("password"));
    }

    @Test
    void usuarioEnEdicionSinClaveEsValidoYRolInvalidoNo() {
        var v = new UsuarioValidator();
        assertTrue(camposConError(v, new UsuarioRequest("40000009", "Diego", "Ramos", "diego@demo.com", null, "ANALISTA", true)).isEmpty());
        assertTrue(camposConError(v, new UsuarioRequest("40000009", "Diego", "Ramos", "diego@demo.com", "Segura2026", "GERENTE", true)).contains("rol"));
    }

    @Test
    void revisionDeDocumentoExigeMotivoYParentesco() {
        var v = new VerificacionDocumentoValidator();
        assertTrue(camposConError(v, new VerificacionDocumentoRequest(EstadoDocumento.RECHAZADO, "mal", null)).contains("observacion"));
        assertTrue(camposConError(v, new VerificacionDocumentoRequest(EstadoDocumento.VALIDADO, null,
                new DatosDocumentoRequest(TipoServicio.LUZ, null, null, null, null, "Rosa X", null, false, null)))
                .contains("datos.parentescoTitular"));
    }

    @Test
    void filtrosConRangosInvertidosSonInvalidos() {
        var v = new FiltroSolicitudesValidator();
        FiltroSolicitudes f = new FiltroSolicitudes();
        f.setDesde(LocalDate.of(2026, 9, 1));
        f.setHasta(LocalDate.of(2026, 8, 1));
        f.setMontoMin(new BigDecimal("5000"));
        f.setMontoMax(new BigDecimal("1000"));
        assertEquals(Set.of("desde", "montoMin"), camposConError(v, f));
    }

    @Test
    void filtroDeTextoDeEntrada() {
        assertEquals("Juan Carlos", FiltroTextoEntrada.limpiar("  Juan   Carlos  "));
        assertEquals("Pago de deudas", FiltroTextoEntrada.limpiar("<script>alert(1)</script>Pago de deudas"));
        assertEquals("Av. Arequipa 123", FiltroTextoEntrada.limpiar("Av. <b>Arequipa</b> 123"));
        assertNull(FiltroTextoEntrada.limpiar("   "));
        assertTrue(FiltroTextoEntrada.esCampoExcluido("password"));
        assertFalse(FiltroTextoEntrada.esCampoExcluido("motivo"));
    }
}
