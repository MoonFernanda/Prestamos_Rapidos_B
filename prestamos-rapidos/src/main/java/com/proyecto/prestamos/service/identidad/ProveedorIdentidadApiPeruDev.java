package com.proyecto.prestamos.service.identidad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

/**
 * Adaptador para ApiPeruDev (https://docs.apiperu.dev), endpoint documentado POST {url-base}/dni
 * con cuerpo {"dni": "..."} y cabecera "Authorization: Bearer TOKEN".
 * <p>
 * Según su documentación, el servicio NO se conecta con RENIEC: usa el padrón reducido de SUNAT y
 * otras fuentes públicas, no devuelve datos de menores de edad y puede no encontrar DNI válidos.
 * Por eso el sistema presenta el resultado como "coincide con fuentes públicas (no RENIEC)" y un
 * "no encontrado" deja la identidad PENDIENTE (no la rechaza).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.identidad.proveedor", havingValue = "apiperu")
public class ProveedorIdentidadApiPeruDev implements ProveedorIdentidad {

    private final String urlBase;
    private final String token;
    private final int maxPorMinuto;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Deque<Long> consultasRecientes = new ArrayDeque<>();

    public ProveedorIdentidadApiPeruDev(@Value("${app.identidad.apiperu.url-base}") String urlBase,
                                        @Value("${app.identidad.apiperu.token}") String token,
                                        @Value("${app.identidad.max-consultas-por-minuto}") int maxPorMinuto,
                                        @Value("${app.identidad.http.timeout-conexion-ms}") int timeoutConexion,
                                        @Value("${app.identidad.http.timeout-lectura-ms}") int timeoutLectura,
                                        ObjectMapper objectMapper) {
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.token = token;
        this.maxPorMinuto = maxPorMinuto;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(timeoutConexion);
        fabrica.setReadTimeout(timeoutLectura);
        this.restClient = RestClient.builder().requestFactory(fabrica).build();
        if (token.isBlank()) {
            log.warn("ApiPeruDev sin token (APIPERU_TOKEN): las verificaciones de identidad quedarán PENDIENTES");
        }
    }

    @Override
    public String nombre() {
        return "ApiPeruDev (fuentes públicas, no RENIEC)";
    }

    @Override
    public boolean esModoPrueba() {
        return false;
    }

    @Override
    public boolean disponible() {
        return !token.isBlank();
    }

    @Override
    public ResultadoConsultaIdentidad consultar(String dni) {
        if (token.isBlank()) {
            return ResultadoConsultaIdentidad.noConfigurado("Falta el token de ApiPeruDev (APIPERU_TOKEN)");
        }
        if (!permitirConsulta()) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS",
                    "Se alcanzó el límite de consultas por minuto; intente más tarde");
        }
        try {
            return restClient.post()
                    .uri(urlBase + "/dni")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + token)
                    .body(Map.of("dni", dni))
                    .exchange((solicitud, respuesta) -> {
                        int estado = respuesta.getStatusCode().value();
                        JsonNode json;
                        try {
                            json = objectMapper.readTree(respuesta.getBody());
                        } catch (Exception e) {
                            json = objectMapper.createObjectNode();
                        }
                        return interpretar(estado, json);
                    });
        } catch (ResourceAccessException e) {
            log.warn("ApiPeruDev no respondió a tiempo o no está disponible");
            return ResultadoConsultaIdentidad.error("TIEMPO_ESPERA", "El servicio de consulta de DNI no respondió a tiempo");
        } catch (RuntimeException e) {
            log.warn("Error inesperado al consultar ApiPeruDev: {}", e.getClass().getSimpleName());
            return ResultadoConsultaIdentidad.error("ERROR_PROVEEDOR", "No se pudo completar la consulta de DNI");
        }
    }

    /** Respuestas documentadas: 200 "found", 404 "document_not_found", 503 "upstream_unavailable". */
    ResultadoConsultaIdentidad interpretar(int estado, JsonNode json) {
        String codigo = json.path("code").asText("");
        if (estado == 404 || "document_not_found".equals(codigo)) {
            return ResultadoConsultaIdentidad.noEncontrado(null);
        }
        if (estado == 401 || estado == 403) {
            return ResultadoConsultaIdentidad.error("CREDENCIALES_INVALIDAS", "ApiPeruDev rechazó el token");
        }
        if (estado == 429) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS", "Se agotó el cupo de consultas del plan");
        }
        if (estado >= 500 || json.path("retryable").asBoolean(false)) {
            return ResultadoConsultaIdentidad.error("PROVEEDOR_NO_DISPONIBLE",
                    "El servicio de consulta no está disponible; intente nuevamente en unos segundos");
        }
        JsonNode data = json.path("data");
        if (estado != 200 || !json.path("success").asBoolean(false) || data.isMissingNode()) {
            return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA", "Respuesta inesperada del servicio de consulta");
        }
        String nombres = texto(data, "nombres");
        String paterno = texto(data, "apellido_paterno");
        if (nombres == null || paterno == null) {
            return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA", "La respuesta no contiene nombres y apellidos");
        }
        return ResultadoConsultaIdentidad.encontrado(nombres, paterno, texto(data, "apellido_materno"),
                texto(data, "codigo_verificacion"), null);
    }

    private static String texto(JsonNode n, String campo) {
        JsonNode v = n.path(campo);
        return v.isMissingNode() || v.isNull() || v.asText().isBlank() ? null : v.asText().trim();
    }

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
