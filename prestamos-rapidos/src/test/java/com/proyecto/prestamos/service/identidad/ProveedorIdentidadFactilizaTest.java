package com.proyecto.prestamos.service.identidad;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Interpretación de las respuestas de Factiliza (GET /v1/dni/info/{dni}) según su documentación. */
class ProveedorIdentidadFactilizaTest {

    private static final String RESPUESTA_DOCUMENTADA = """
            {"status":200,"success":true,"message":"Exito","data":{"numero":"27427864","nombres":"JOSE PEDRO",
            "apellido_paterno":"CASTILLO","apellido_materno":"TERRONES","nombre_completo":"CASTILLO TERRONES, JOSE PEDRO",
            "departamento":"CAJAMARCA","provincia":"CHOTA","distrito":"TACABAMBA","direccion":"CASERIO PUÑA",
            "ubigeo":["06","0604","060417"],"fecha_nacimiento":"","sexo":""}}""";

    private final ObjectMapper mapper = new ObjectMapper();
    private final ProveedorIdentidadFactiliza proveedor =
            new ProveedorIdentidadFactiliza("https://api.factiliza.com", "token-de-prueba", 30, 1000, 1000, mapper);

    private ResultadoConsultaIdentidad interpretar(int http, String json, String dni) throws Exception {
        return proveedor.interpretar(http, mapper.readTree(json), dni);
    }

    @Test
    void esUnProveedorPrivadoNoOficial() {
        assertTrue(proveedor.nombre().contains("no RENIEC"));
        assertFalse(proveedor.esFuenteOficial());
        assertFalse(proveedor.noEncontradoEsConcluyente(), "un 'no encontrado' deja la identidad PENDIENTE");
    }

    @Test
    void laRespuestaDocumentadaSeLeeSoloConNombres() throws Exception {
        ResultadoConsultaIdentidad r = interpretar(200, RESPUESTA_DOCUMENTADA, "27427864");
        assertEquals(ResultadoConsultaIdentidad.Tipo.ENCONTRADO, r.tipo());
        assertEquals("JOSE PEDRO", r.nombres());
        assertEquals("CASTILLO", r.apellidoPaterno());
        assertEquals("TERRONES", r.apellidoMaterno());
        assertFalse(r.toString().contains("CHOTA"), "la ubicación no se conserva");
        assertFalse(r.toString().contains("PUÑA"), "la dirección no se conserva");
    }

    @Test
    void unaRespuestaDeOtroDocumentoSeRechaza() throws Exception {
        ResultadoConsultaIdentidad r = interpretar(200, RESPUESTA_DOCUMENTADA, "11111111");
        assertEquals(ResultadoConsultaIdentidad.Tipo.ERROR, r.tipo());
        assertEquals("RESPUESTA_INVALIDA", r.codigo());
    }

    @Test
    void noEncontradoSeDetectaPorHttpPorCuerpoOPorDatosVacios() throws Exception {
        assertEquals(ResultadoConsultaIdentidad.Tipo.NO_ENCONTRADO, interpretar(404, "{}", "27427864").tipo());
        assertEquals(ResultadoConsultaIdentidad.Tipo.NO_ENCONTRADO, interpretar(200, "{\"status\":404,\"success\":false}", "27427864").tipo());
        assertEquals(ResultadoConsultaIdentidad.Tipo.NO_ENCONTRADO, interpretar(200, "{\"status\":200,\"success\":true,\"data\":{}}", "27427864").tipo());
    }

    @Test
    void losErroresSeTraducenConSuSignificadoHttpEstandar() throws Exception {
        assertEquals("CREDENCIALES_INVALIDAS", interpretar(401, "{}", "27427864").codigo());
        assertEquals("CREDENCIALES_INVALIDAS", interpretar(403, "{}", "27427864").codigo());
        assertEquals("LIMITE_CONSULTAS", interpretar(429, "{}", "27427864").codigo());
        assertEquals("PROVEEDOR_NO_DISPONIBLE", interpretar(503, "{}", "27427864").codigo());
        ResultadoConsultaIdentidad plan = interpretar(402, "{\"status\":402,\"success\":false,\"message\":\"Sin consultas\"}", "27427864");
        assertEquals("ERROR_PROVEEDOR", plan.codigo());
        assertTrue(plan.mensaje().contains("Sin consultas"));
    }

    @Test
    void sinTokenNoEstaDisponibleYNoConsulta() {
        ProveedorIdentidadFactiliza sinToken =
                new ProveedorIdentidadFactiliza("https://api.factiliza.com", "", 30, 1000, 1000, mapper);
        assertFalse(sinToken.disponible());
        assertEquals(ResultadoConsultaIdentidad.Tipo.NO_CONFIGURADO, sinToken.consultar("27427864").tipo());
    }
}
