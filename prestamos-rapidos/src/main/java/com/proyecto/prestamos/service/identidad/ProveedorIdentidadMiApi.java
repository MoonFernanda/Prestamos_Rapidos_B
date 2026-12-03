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

/**
 * Adaptador para MiAPI Cloud (https://miapi.cloud/apis/consulta-dni/):
 * GET {url-base}/v1/dni/{dni} con la cabecera "Authorization: Bearer TOKEN".
 * <p>
 * Respuesta documentada: {"success":true,"datos":{"dni","nombres","ape_paterno","ape_materno",
 * "fecha_nacimiento","edad","domiciliado":{...}}}. Solo se usan los nombres: la dirección, la edad y la fecha de
 * nacimiento NO se guardan (minimización de datos, Ley N.° 29733). Es un proveedor PRIVADO (no RENIEC), así que un
 * "no encontrado" deja la identidad PENDIENTE y no la rechaza. El plan gratuito permite 10 consultas al mes.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.identidad.proveedor", havingValue = "miapi")
public class ProveedorIdentidadMiApi implements ProveedorIdentidad {

    private final String urlBase;
    private final String token;
    private final int maxPorMinuto;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Deque<Long> consultasRecientes = new ArrayDeque<>();

    public ProveedorIdentidadMiApi(@Value("${app.identidad.miapi.url-base:https://miapi.cloud}") String urlBase,
                                       @Value("${app.identidad.miapi.token:}") String token,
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
            log.warn("MiAPI Cloud sin token (MIAPI_TOKEN): las verificaciones de identidad quedarán PENDIENTES");
        }
    }

    @Override
    public String nombre() {
        return "MiAPI Cloud (privado, no RENIEC)";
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
            return ResultadoConsultaIdentidad.noConfigurado("Falta el token de MiAPI Cloud (MIAPI_TOKEN)");
        }
        if (!permitirConsulta()) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS",
                    "Se alcanzó el límite de consultas por minuto; intente más tarde");
        }
        try {
            return restClient.get()
                    .uri(urlBase + "/v1/dni/{dni}", dni)
                    .accept(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + token)
                    .exchange((solicitud, respuesta) -> {
                        int estado = respuesta.getStatusCode().value();
                        JsonNode json;
                        try {
                            json = objectMapper.readTree(respuesta.getBody());
                        } catch (Exception e) {
                            json = objectMapper.createObjectNode();
                        }
                        return interpretar(estado, json, dni);
                    });
        } catch (ResourceAccessException e) {
            log.warn("MiAPI Cloud no respondió a tiempo o no está disponible");
            return ResultadoConsultaIdentidad.error("TIEMPO_ESPERA", "El servicio de consulta de DNI no respondió a tiempo");
        } catch (RuntimeException e) {
            log.warn("Error inesperado al consultar MiAPI Cloud: {}", e.getClass().getSimpleName());
            return ResultadoConsultaIdentidad.error("ERROR_PROVEEDOR", "No se pudo completar la consulta de DNI");
        }
    }

    /** Interpreta la respuesta con el significado estándar de los códigos HTTP (no se asume ningún código propio). */
    ResultadoConsultaIdentidad interpretar(int estadoHttp, JsonNode json, String dniConsultado) {
        if (estadoHttp == 401 || estadoHttp == 403) {
            return ResultadoConsultaIdentidad.error("CREDENCIALES_INVALIDAS", "MiAPI Cloud rechazó el token");
        }
        if (estadoHttp == 404) {
            return ResultadoConsultaIdentidad.noEncontrado(null);
        }
        if (estadoHttp == 429) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS", "Se agotó el cupo de consultas del plan");
        }
        if (estadoHttp >= 500) {
            return ResultadoConsultaIdentidad.error("PROVEEDOR_NO_DISPONIBLE",
                    "El servicio de consulta no está disponible; intente nuevamente en unos segundos");
        }
        if (estadoHttp != 200 || !json.path("success").asBoolean(true)) {
            String mensaje = json.path("message").asText("");
            log.warn("MiAPI Cloud respondió con estado {}: {}", estadoHttp,
                    mensaje.length() > 100 ? mensaje.substring(0, 100) : mensaje);
            return ResultadoConsultaIdentidad.error("ERROR_PROVEEDOR", "El servicio de consulta rechazó la solicitud");
        }
        JsonNode data = json.path("datos");
        String nombres = texto(data, "nombres");
        String paterno = texto(data, "ape_paterno");
        if (nombres == null && paterno == null) {
            return ResultadoConsultaIdentidad.noEncontrado(null);   // 200 sin datos de la persona
        }
        if (nombres == null || paterno == null) {
            return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA", "La respuesta no contiene nombres y apellidos");
        }
        String numero = texto(data, "dni");
        if (numero != null && dniConsultado != null && !numero.equals(dniConsultado)) {
            return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA", "La respuesta corresponde a otro documento");
        }
        return ResultadoConsultaIdentidad.encontrado(nombres, paterno, texto(data, "ape_materno"), null, null);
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
