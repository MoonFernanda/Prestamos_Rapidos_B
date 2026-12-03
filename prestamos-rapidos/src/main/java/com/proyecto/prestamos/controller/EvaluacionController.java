package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.EvaluacionDto;
import com.proyecto.prestamos.service.EvaluacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Evaluación de riesgo (RF10, RF11). */
@RestController
@RequestMapping("/api/evaluaciones")
@RequiredArgsConstructor
public class EvaluacionController {

    private final EvaluacionService evaluacionService;

    @GetMapping("/{solicitudId}")
    @PreAuthorize("hasAnyRole('ANALISTA','APROBADOR','ADMIN')")
    public EvaluacionDto ultima(@PathVariable Long solicitudId) {
        return evaluacionService.ultimaEvaluacion(solicitudId);
    }

    /** Ejecuta el motor. Si se envía ?dni=, se verifica que corresponda a la solicitud. */
    @PostMapping("/{solicitudId}")
    @PreAuthorize("hasRole('ANALISTA')")
    public EvaluacionDto evaluar(@PathVariable Long solicitudId,
                                 @RequestParam(required = false) String dni) {
        return (dni == null || dni.isBlank())
                ? evaluacionService.evaluarRiesgo(solicitudId)
                : evaluacionService.evaluarRiesgo(dni.trim(), solicitudId);
    }
}
