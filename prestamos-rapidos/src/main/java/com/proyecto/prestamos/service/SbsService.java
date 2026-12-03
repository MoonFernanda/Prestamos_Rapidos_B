package com.proyecto.prestamos.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.prestamos.dto.ConsultaSbsDto;
import com.proyecto.prestamos.dto.SbsArchivoJson;
import com.proyecto.prestamos.dto.SbsRegistroJson;
import com.proyecto.prestamos.entity.enums.CalificacionSbs;
import com.proyecto.prestamos.exception.JsonSimuladoInvalidoException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Actor externo SBS SIMULADO (RF07). Lee data/reporte_sbs.json con Jackson.
 * No existe conexión real con la SBS.
 */
@Slf4j
@Service
public class SbsService {

    private static final String CODIGO_JSON_INVALIDO = "SBS_JSON_INVALIDO";

    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;
    private final String rutaArchivo;

    public SbsService(ObjectMapper objectMapper, ResourceLoader resourceLoader,
                      @Value("${app.datos.sbs-archivo}") String rutaArchivo) {
        this.objectMapper = objectMapper;
        this.resourceLoader = resourceLoader;
        this.rutaArchivo = rutaArchivo;
    }

    public ConsultaSbsDto consultarPorDni(String dni) {
        SbsArchivoJson archivo = leerArchivo();
        SbsRegistroJson r = archivo.clientes().stream()
                .filter(c -> dni.equals(c.dni()))
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("REPORTE_SBS_NO_ENCONTRADO",
                        "No existe reporte SBS simulado para el DNI " + dni));

        if (r.calificacion() == null || r.deudaTotal() == null
                || r.creditosActivos() == null || r.diasAtraso() == null) {
            throw new JsonSimuladoInvalidoException(CODIGO_JSON_INVALIDO,
                    "El reporte SBS simulado del DNI " + dni + " tiene campos obligatorios vacíos");
        }

        CalificacionSbs calificacion;
        try {
            calificacion = CalificacionSbs.desdeTexto(r.calificacion());
        } catch (IllegalArgumentException e) {
            throw new JsonSimuladoInvalidoException(CODIGO_JSON_INVALIDO,
                    "Calificación SBS no reconocida en el JSON: " + r.calificacion());
        }

        return new ConsultaSbsDto(true, archivo.fuente(), archivo.aviso(), archivo.fechaProceso(),
                r.dni(), r.nombres(), calificacion.name(), calificacion.getCodigo(),
                calificacion.getDescripcion(), r.distribucion(), r.deudaTotal(), r.creditosActivos(),
                r.diasAtraso(), r.detalle() == null ? 0 : r.detalle().size(),
                r.detalle() == null ? List.of() : r.detalle(), aJson(r));
    }

    private SbsArchivoJson leerArchivo() {
        Resource recurso = resourceLoader.getResource(rutaArchivo);
        try (InputStream in = recurso.getInputStream()) {
            SbsArchivoJson archivo = objectMapper.readValue(in, SbsArchivoJson.class);
            if (archivo == null || archivo.clientes() == null) {
                throw new JsonSimuladoInvalidoException(CODIGO_JSON_INVALIDO,
                        "El JSON simulado de la SBS no contiene la lista 'clientes'");
            }
            return archivo;
        } catch (IOException e) {
            log.error("No se pudo leer {}: {}", rutaArchivo, e.getMessage());
            throw new JsonSimuladoInvalidoException(CODIGO_JSON_INVALIDO,
                    "No se pudo leer el archivo JSON simulado de la SBS");
        }
    }

    private String aJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
