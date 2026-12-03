package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.SolicitudDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Lanza la evaluación automática justo después de crear una solicitud.
 * NO es transaccional a propósito: la evaluación corre en su propia transacción y, si falla
 * (por ejemplo, el DNI no tiene reporte en la SBS o el Buró simulados), solo se revierte la evaluación;
 * la solicitud ya creada queda PENDIENTE para que la revise el analista.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AutomatizacionService {

    private final EvaluacionService evaluacionService;
    private final SolicitudService solicitudService;
    private final AuditoriaService auditoria;

    public SolicitudDto procesarNuevaSolicitud(SolicitudDto creada) {
        try {
            evaluacionService.evaluarComoSistema(creada.id());
            return solicitudService.dto(creada.id());
        } catch (RuntimeException e) {
            log.info("Evaluación automática omitida para la solicitud {}: {}", creada.id(), e.getMessage());
            auditoria.registrar(UsuarioSistemaService.EMAIL, "EVALUACION_AUTOMATICA_OMITIDA", "SolicitudPrestamo",
                    creada.id(), "Queda pendiente para el analista: " + e.getMessage());
            return creada;
        }
    }
}
