package com.proyecto.prestamos.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.prestamos.dto.BuroArchivoJson;
import com.proyecto.prestamos.dto.BuroRegistroJson;
import com.proyecto.prestamos.dto.ConsultaBuroDto;
import com.proyecto.prestamos.exception.JsonSimuladoInvalidoException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;

/**
 * Actor externo Buró de crédito SIMULADO (RF08). Lee data/buro_credito.json.
 * No existe conexión real con Equifax/Infocorp ni Sentinel.
 */
@Slf4j
@Service
public class BuroService {

    private static final String CODIGO_JSON_INVALIDO = "BURO_JSON_INVALIDO";

    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;
    private final String rutaArchivo;

    public BuroService(ObjectMapper objectMapper, ResourceLoader resourceLoader,
                       @Value("${app.datos.buro-archivo}") String rutaArchivo) {
        this.objectMapper = objectMapper;
        this.resourceLoader = resourceLoader;
        this.rutaArchivo = rutaArchivo;
    }

    public ConsultaBuroDto consultarPorDni(String dni) {
        BuroArchivoJson archivo = leerArchivo();
        BuroRegistroJson r = archivo.clientes().stream()
                .filter(c -> dni.equals(c.dni()))
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("REPORTE_BURO_NO_ENCONTRADO",
                        "No existe reporte del Buró simulado para el DNI " + dni));

        if (r.score() == null || r.deudaTotal() == null
                || r.creditosActivos() == null || r.diasAtraso() == null) {
            throw new JsonSimuladoInvalidoException(CODIGO_JSON_INVALIDO,
                    "El reporte del Buró simulado del DNI " + dni + " tiene campos obligatorios vacíos");
        }

        return new ConsultaBuroDto(true, archivo.fuente(), archivo.aviso(), archivo.fechaProceso(),
                r.dni(), r.nombres(), r.score(), r.nivelScore(), r.semaforoActual(), r.semaforos12m(),
                r.deudaTotal(), r.deudaImpaga() == null ? BigDecimal.ZERO : r.deudaImpaga(),
                r.creditosActivos(), r.diasAtraso(),
                r.historialPagos() == null ? List.of() : r.historialPagos(), aJson(r));
    }

    private BuroArchivoJson leerArchivo() {
        Resource recurso = resourceLoader.getResource(rutaArchivo);
        try (InputStream in = recurso.getInputStream()) {
            BuroArchivoJson archivo = objectMapper.readValue(in, BuroArchivoJson.class);
            if (archivo == null || archivo.clientes() == null) {
                throw new JsonSimuladoInvalidoException(CODIGO_JSON_INVALIDO,
                        "El JSON simulado del Buró no contiene la lista 'clientes'");
            }
            return archivo;
        } catch (IOException e) {
            log.error("No se pudo leer {}: {}", rutaArchivo, e.getMessage());
            throw new JsonSimuladoInvalidoException(CODIGO_JSON_INVALIDO,
                    "No se pudo leer el archivo JSON simulado del Buró");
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
