package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.ConsultaBuroDto;
import com.proyecto.prestamos.dto.ConsultaSbsDto;
import com.proyecto.prestamos.service.AuditoriaService;
import com.proyecto.prestamos.service.BuroService;
import com.proyecto.prestamos.service.SbsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Consultas a los actores externos SIMULADOS SBS (RF07) y Buró (RF08). */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ANALISTA','APROBADOR','ADMIN')")
public class ReporteCrediticioController {

    private final SbsService sbsService;
    private final BuroService buroService;
    private final AuditoriaService auditoria;

    @GetMapping("/sbs/{dni}")
    public ConsultaSbsDto consultarSbs(@PathVariable String dni) {
        ConsultaSbsDto r = sbsService.consultarPorDni(dni);
        auditoria.registrar("CONSULTA_SBS", "Cliente", null, "Consulta SBS simulada del DNI " + dni);
        return r;
    }

    @GetMapping("/buro/{dni}")
    public ConsultaBuroDto consultarBuro(@PathVariable String dni) {
        ConsultaBuroDto r = buroService.consultarPorDni(dni);
        auditoria.registrar("CONSULTA_BURO", "Cliente", null, "Consulta Buró simulada del DNI " + dni);
        return r;
    }
}
