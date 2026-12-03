package com.proyecto.prestamos.service.identidad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Adaptador HTTP genérico y configurable para el proveedor AUTORIZADO con el que se firme convenio.
 * IDENTIDAD_PROVEEDOR=reniec lo presenta como "RENIEC (convenio)"; =http como un proveedor formal cualquiera.
 * RENIEC solo entrega datos a personas jurídicas constituidas en el Perú, notarías y entidades públicas con
 * convenio firmado: la URL, el token y los campos los define el contrato (no se inventa ningún endpoint). No trae ningún endpoint por defecto:
 * la URL, la cabecera de autenticación, el token y la ubicación de cada campo en la respuesta JSON
 * se definen con variables de entorno según el contrato del proveedor.
 * <p>
 * Si falta cualquier dato de configuración, se comporta como "no configurado" (identidad PENDIENTE).
 */
@Slf4j
@Component
@ConditionalOnExpression("'${app.identidad.proveedor:ninguno}'=='http' or '${app.identidad.proveedor:ninguno}'=='reniec'")
public class ProveedorIdentidadHttp implements ProveedorIdentidad {

    private final boolean modoReniec;
    private final String nombreProveedor;
    private final String urlConsulta;
    private final String cabeceraToken;
    private final String prefijoToken;
    private final String token;
    private final String campoNombres;
    private final String campoPaterno;
    private final String campoMaterno;
    private final String campoOperacion;
    private final int maxPorMinuto;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final Deque<Long> consultasRecientes = new ArrayDeque<>();

    public ProveedorIdentidadHttp(
            @Value("${app.identidad.proveedor}") String modo,
            @Value("${app.identidad.http.nombre-proveedor}") String nombreProveedor,
            @Value("${app.identidad.http.url-consulta}") String urlConsulta,
            @Value("${app.identidad.http.cabecera-token}") String cabeceraToken,
            @Value("${app.identidad.http.prefijo-token}") String prefijoToken,
            @Value("${app.identidad.http.token}") String token,
            @Value("${app.identidad.http.campo-nombres}") String campoNombres,
            @Value("${app.identidad.http.campo-apellido-paterno}") String campoPaterno,
            @Value("${app.identidad.http.campo-apellido-materno}") String campoMaterno,
            @Value("${app.identidad.http.campo-id-operacion}") String campoOperacion,
            @Value("${app.identidad.http.timeout-conexion-ms}") int timeoutConexion,
            @Value("${app.identidad.http.timeout-lectura-ms}") int timeoutLectura,
            @Value("${app.identidad.max-consultas-por-minuto}") int maxPorMinuto,
            ObjectMapper objectMapper) {
        this.modoReniec = "reniec".equalsIgnoreCase(modo);
        this.nombreProveedor = nombreProveedor;
        this.urlConsulta = urlConsulta;
        this.cabeceraToken = cabeceraToken;
        this.prefijoToken = prefijoToken;
        this.token = token;
        this.campoNombres = campoNombres;
        this.campoPaterno = campoPaterno;
        this.campoMaterno = campoMaterno;
        this.campoOperacion = campoOperacion;
        this.maxPorMinuto = maxPorMinuto;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(timeoutConexion);
        fabrica.setReadTimeout(timeoutLectura);
        this.restClient = RestClient.builder().requestFactory(fabrica).build();
        if (!configurado()) {
            log.warn("Proveedor de identidad HTTP sin configuración completa: las verificaciones quedarán PENDIENTES");
        }
    }

    @Override
    public String nombre() {
        // "reniec": servicio de RENIEC contratado por convenio (consulta en línea / web service de datos)
        return modoReniec ? "RENIEC (convenio)" : nombreProveedor;
    }

    @Override
    public boolean disponible() {
        return configurado();
    }

    @Override
    public boolean esModoPrueba() {
        return false;
    }

    /** Pensado para la fuente oficial con convenio (RENIEC): "no encontrado" sí es concluyente. */
    @Override
    public boolean esFuenteOficial() {
        return true;
    }

    @Override
    public boolean noEncontradoEsConcluyente() {
        return true;
    }

    @Override
    public ResultadoConsultaIdentidad consultar(String dni) {
        if (!configurado()) {
            return ResultadoConsultaIdentidad.noConfigurado(
                    "Faltan credenciales o la configuración del proveedor de identidad");
        }
        if (!permitirConsulta()) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS",
                    "Se alcanzó el límite de consultas por minuto; intente más tarde");
        }
        try {
            return restClient.get()
                    .uri(urlConsulta, dni)
                    .header(cabeceraToken, prefijoToken + token)
                    .exchange((solicitud, respuesta) -> interpretar(respuesta.getStatusCode(), respuesta.getBody()));
        } catch (ResourceAccessException e) {
            log.warn("Proveedor de identidad no disponible o sin respuesta a tiempo");
            return ResultadoConsultaIdentidad.error("TIEMPO_ESPERA", "El proveedor de identidad no respondió a tiempo");
        } catch (RuntimeException e) {
            log.warn("Error inesperado al consultar el proveedor de identidad: {}", e.getClass().getSimpleName());
            return ResultadoConsultaIdentidad.error("ERROR_PROVEEDOR", "No se pudo completar la consulta de identidad");
        }
    }

    private ResultadoConsultaIdentidad interpretar(HttpStatusCode estado, InputStream cuerpo) {
        int codigo = estado.value();
        if (codigo == 404) {
            return ResultadoConsultaIdentidad.noEncontrado(null);
        }
        if (codigo == 401 || codigo == 403) {
            return ResultadoConsultaIdentidad.error("CREDENCIALES_INVALIDAS", "El proveedor rechazó las credenciales");
        }
        if (codigo == 429) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS", "El proveedor indicó límite de consultas excedido");
        }
        if (!estado.is2xxSuccessful()) {
            return ResultadoConsultaIdentidad.error("PROVEEDOR_NO_DISPONIBLE", "El proveedor respondió con estado " + codigo);
        }
        try {
            JsonNode json = objectMapper.readTree(cuerpo);
            String nombres = texto(json, campoNombres);
            String paterno = texto(json, campoPaterno);
            String materno = texto(json, campoMaterno);
            String operacion = campoOperacion.isBlank() ? null : texto(json, campoOperacion);
            if (nombres == null || paterno == null) {
                return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA",
                        "La respuesta del proveedor no contiene los campos configurados");
            }
            return ResultadoConsultaIdentidad.encontrado(nombres, paterno, materno, operacion);
        } catch (Exception e) {
            return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA", "La respuesta del proveedor no es un JSON válido");
        }
    }

    /** Lee un campo con notación JSON Pointer, p. ej. "/datos/nombres". */
    private static String texto(JsonNode json, String puntero) {
        JsonNode n = json.at(puntero);
        return n.isMissingNode() || n.isNull() || n.asText().isBlank() ? null : n.asText().trim();
    }

    private boolean configurado() {
        return !urlConsulta.isBlank() && !token.isBlank() && !campoNombres.isBlank() && !campoPaterno.isBlank();
    }

    /** Límite local de consultas por minuto (protege la cuota contratada con el proveedor). */
    private synchronized boolean permitirConsulta() {
        long ahora = System.currentTimeMillis();
        while (!consultasRecientes.isEmpty() && ahora - consultasRecientes.peekFirst() > 60_000) {
            consultasRecientes.pollFirst();
        }
        if (consultasRecientes.size() >= maxPorMinuto) {
            return false;
        }
        consultasRecientes.addLast(ahora);
        return true;
    }
}
