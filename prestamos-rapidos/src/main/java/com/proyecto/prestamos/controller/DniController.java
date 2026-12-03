package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.DniAutocompletadoDto;
import com.proyecto.prestamos.service.ConsultaDniRegistroService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Público (sin sesión): autocompleta nombres al registrarse. Ver ConsultaDniRegistroService para las protecciones. */
@RestController
@RequestMapping("/api/auth/dni")
@RequiredArgsConstructor
public class DniController {

    private final ConsultaDniRegistroService servicio;

    @GetMapping("/{dni}")
    public DniAutocompletadoDto consultar(@PathVariable String dni, HttpServletRequest req) {
        return servicio.consultar(dni, req.getRemoteAddr());
    }
}
