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
 * Adaptador para Factiliza (https://docs.factiliza.com), endpoint documentado
 * GET {url-base}/v1/dni/info/{dni} con la cabecera "Authorization: Bearer TOKEN".
 * <p>
 * Respuesta documentada: {"status":200,"success":true,"message":"Exito","data":{"numero","nombres",
 * "apellido_paterno","apellido_materno","nombre_completo","departamento","provincia","distrito",...}}.
 * <p>
 * Factiliza es un proveedor PRIVADO y no declara que sus datos sean una consulta directa a RENIEC; por eso el
 * sistema lo trata como fuente NO oficial: un "no encontrado" deja la identidad PENDIENTE (no la rechaza) y al
 * cliente se le muestra que no es una verificación oficial de RENIEC. No devuelve dígito verificador, así que
 * solo se comparan nombres y apellidos. Del cuerpo solo se usan los nombres: la dirección y la ubicación que
 * también devuelve NO se guardan (minimización de datos, Ley N.° 29733).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.identidad.proveedor", havingValue = "factiliza")
public class ProveedorIdentidadFactiliza implements ProveedorIdentidad {

    private final String urlBase;
    private final String token;
    private final int maxPorMinuto;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Deque<Long> consultasRecientes = new ArrayDeque<>();

    public ProveedorIdentidadFactiliza(@Value("${app.identidad.factiliza.url-base:https://api.factiliza.com}") String urlBase,
                                       @Value("${app.identidad.factiliza.token:}") String token,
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
            log.warn("Factiliza sin token (FACTILIZA_TOKEN): las verificaciones de identidad quedarán PENDIENTES");
        }
    }

    @Override
    public String nombre() {
        return "Factiliza (proveedor privado, no RENIEC)";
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
            return ResultadoConsultaIdentidad.noConfigurado("Falta el token de Factiliza (FACTILIZA_TOKEN)");
        }
        if (!permitirConsulta()) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS",
                    "Se alcanzó el límite de consultas por minuto; intente más tarde");
        }
        try {
            return restClient.get()
                    .uri(urlBase + "/v1/dni/info/{dni}", dni)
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
            log.warn("Factiliza no respondió a tiempo o no está disponible");
            return ResultadoConsultaIdentidad.error("TIEMPO_ESPERA", "El servicio de consulta de DNI no respondió a tiempo");
        } catch (RuntimeException e) {
            log.warn("Error inesperado al consultar Factiliza: {}", e.getClass().getSimpleName());
            return ResultadoConsultaIdentidad.error("ERROR_PROVEEDOR", "No se pudo completar la consulta de DNI");
        }
    }

    /**
     * Interpreta la respuesta. Factiliza repite el estado HTTP en el campo "status" del cuerpo, por eso se
     * revisan ambos. Los códigos de error se tratan con su significado estándar de HTTP (401/403 credencial,
     * 404 no encontrado, 429 límite, 5xx servicio); no se asume ningún código propio no documentado.
     */
    ResultadoConsultaIdentidad interpretar(int estadoHttp, JsonNode json, String dniConsultado) {
        int estado = json.path("status").asInt(estadoHttp);
        if (estadoHttp == 401 || estadoHttp == 403 || estado == 401 || estado == 403) {
            return ResultadoConsultaIdentidad.error("CREDENCIALES_INVALIDAS", "Factiliza rechazó el token");
        }
        if (estadoHttp == 404 || estado == 404) {
            return ResultadoConsultaIdentidad.noEncontrado(null);
        }
        if (estadoHttp == 429 || estado == 429) {
            return ResultadoConsultaIdentidad.error("LIMITE_CONSULTAS", "Se agotó el cupo de consultas del plan");
        }
        if (estadoHttp >= 500 || estado >= 500) {
            return ResultadoConsultaIdentidad.error("PROVEEDOR_NO_DISPONIBLE",
                    "El servicio de consulta no está disponible; intente nuevamente en unos segundos");
        }
        if (estadoHttp != 200 || estado != 200 || !json.path("success").asBoolean(true)) {
            String mensaje = json.path("message").asText("");
            log.warn("Factiliza respondió con estado {} ({}): {}", estadoHttp, estado,
                    mensaje.length() > 100 ? mensaje.substring(0, 100) : mensaje);
            return ResultadoConsultaIdentidad.error("ERROR_PROVEEDOR",
                    "El servicio de consulta rechazó la solicitud" + (mensaje.isBlank() ? ""
                            : ": " + (mensaje.length() > 100 ? mensaje.substring(0, 100) : mensaje)));
        }
        JsonNode data = json.path("data");
        String nombres = texto(data, "nombres");
        String paterno = texto(data, "apellido_paterno");
        if (nombres == null && paterno == null) {
            return ResultadoConsultaIdentidad.noEncontrado(null);   // 200 sin datos de la persona
        }
        if (nombres == null || paterno == null) {
            return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA", "La respuesta no contiene nombres y apellidos");
        }
        String numero = texto(data, "numero");
        if (numero != null && dniConsultado != null && !numero.equals(dniConsultado)) {
            return ResultadoConsultaIdentidad.error("RESPUESTA_INVALIDA", "La respuesta corresponde a otro documento");
        }
        // Factiliza no entrega dígito verificador: solo se comparan nombres y apellidos
        return ResultadoConsultaIdentidad.encontrado(nombres, paterno, texto(data, "apellido_materno"), null, null);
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
