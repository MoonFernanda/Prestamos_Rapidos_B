package com.proyecto.prestamos.service.identidad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.Arrays;
import java.util.UUID;

/**
 * Proveedor de PRUEBAS para el entorno académico: lee datos FICTICIOS de
 * data/identidad_pruebas.json. Todos sus resultados quedan marcados como modo_prueba
 * y la interfaz los muestra como "PRUEBA - sin validez".
 * Se niega a arrancar si el perfil "prod" está activo.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.identidad.proveedor", havingValue = "pruebas")
public class ProveedorIdentidadPruebas implements ProveedorIdentidad {

    private final JsonNode datos;

    public ProveedorIdentidadPruebas(Environment entorno, ObjectMapper objectMapper) throws Exception {
        if (Arrays.asList(entorno.getActiveProfiles()).contains("prod")) {
            throw new IllegalStateException("El proveedor de identidad de PRUEBAS no puede usarse con el perfil prod");
        }
        try (InputStream in = new ClassPathResource("data/identidad_pruebas.json").getInputStream()) {
            this.datos = objectMapper.readTree(in).path("personas");
        }
        log.warn("Proveedor de identidad en MODO PRUEBAS: los resultados no tienen validez");
    }

    @Override
    public String nombre() {
        return "PRUEBAS (datos ficticios)";
    }

    @Override
    public boolean esModoPrueba() {
        return true;
    }

    @Override
    public boolean noEncontradoEsConcluyente() {
        return true;
    }

    @Override
    public ResultadoConsultaIdentidad consultar(String dni) {
        String operacion = "PRUEBA-" + UUID.randomUUID().toString().substring(0, 8);
        for (JsonNode p : datos) {
            if (dni.equals(p.path("dni").asText())) {
                return ResultadoConsultaIdentidad.encontrado(p.path("nombres").asText(),
                        p.path("apellidoPaterno").asText(), p.path("apellidoMaterno").asText(null),
                        p.path("codigoVerificacion").asText(null), operacion);
            }
        }
        return ResultadoConsultaIdentidad.noEncontrado(operacion);
    }
}
