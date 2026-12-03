package com.proyecto.prestamos.service.identidad;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Interpreta las respuestas de ejemplo publicadas en https://docs.apiperu.dev/referencia/consultar-dni */
class ProveedorIdentidadApiPeruDevTest {

    private final ObjectMapper om = new ObjectMapper();
    private final ProveedorIdentidadApiPeruDev proveedor =
            new ProveedorIdentidadApiPeruDev("https://api.apiperu.dev", "token-de-prueba", 30, 1000, 1000, om);

    @Test
    void respuesta200DevuelveNombresYDigito() throws Exception {
        var r = proveedor.interpretar(200, om.readTree("""
                {"success":true,"code":"found","retryable":false,
                 "data":{"numero":"44556677","nombre_completo":"PEREZ GARCIA JUAN CARLOS","nombres":"JUAN CARLOS",
                         "apellido_paterno":"PEREZ","apellido_materno":"GARCIA","codigo_verificacion":3},"time":0.42}"""));
        assertEquals(ResultadoConsultaIdentidad.Tipo.ENCONTRADO, r.tipo());
        assertEquals("JUAN CARLOS", r.nombres());
        assertEquals("PEREZ", r.apellidoPaterno());
        assertEquals("3", r.digitoVerificador());
    }

    @Test
    void respuesta404EsNoEncontrado() throws Exception {
        var r = proveedor.interpretar(404, om.readTree("""
                {"success":false,"code":"document_not_found","retryable":false,"message":"El DNI no existe"}"""));
        assertEquals(ResultadoConsultaIdentidad.Tipo.NO_ENCONTRADO, r.tipo());
        assertFalse(proveedor.noEncontradoEsConcluyente(), "fuente pública: no debe rechazar");
    }

    @Test
    void respuesta503EsErrorReintentable() throws Exception {
        var r = proveedor.interpretar(503, om.readTree("""
                {"success":false,"code":"upstream_unavailable","retryable":true,"message":"..."}"""));
        assertEquals(ResultadoConsultaIdentidad.Tipo.ERROR, r.tipo());
        assertEquals("PROVEEDOR_NO_DISPONIBLE", r.codigo());
    }

    @Test
    void tokenInvalidoOCupoAgotado() throws Exception {
        assertEquals("CREDENCIALES_INVALIDAS", proveedor.interpretar(401, om.createObjectNode()).codigo());
        assertEquals("LIMITE_CONSULTAS", proveedor.interpretar(429, om.createObjectNode()).codigo());
    }

    @Test
    void sinTokenQuedaNoConfiguradoSinLlamarAlServicio() {
        var sinToken = new ProveedorIdentidadApiPeruDev("https://api.apiperu.dev", "", 30, 1000, 1000, om);
        assertEquals(ResultadoConsultaIdentidad.Tipo.NO_CONFIGURADO, sinToken.consultar("12345678").tipo());
    }

    @Test
    void elNombreIndicaQueNoEsReniec() {
        assertTrue(proveedor.nombre().contains("no RENIEC"));
        assertFalse(proveedor.esFuenteOficial());
    }
}
