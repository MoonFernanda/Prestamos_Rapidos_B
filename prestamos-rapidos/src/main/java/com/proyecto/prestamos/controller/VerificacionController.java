package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.EstadoProveedorIdentidadDto;
import com.proyecto.prestamos.dto.VerificacionManualRequest;
import com.proyecto.prestamos.dto.EstadoVerificacionesDto;
import com.proyecto.prestamos.dto.ReintentoIdentidadRequest;
import com.proyecto.prestamos.dto.VerificacionIdentidadDto;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.service.ClienteService;
import com.proyecto.prestamos.service.VerificacionClienteService;
import com.proyecto.prestamos.service.VerificacionIdentidadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Estado de verificación de identidad, ingresos y domicilio. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VerificacionController {

    private final VerificacionClienteService verificacionClienteService;
    private final VerificacionIdentidadService identidadService;
    private final ClienteService clienteService;
    private final UsuarioActual usuarioActual;

    /** El cliente consulta sus tres verificaciones. */
    @GetMapping("/clientes/me/verificaciones")
    @PreAuthorize("hasRole('CLIENTE')")
    public EstadoVerificacionesDto misVerificaciones() {
        return verificacionClienteService.delClienteActual();
    }

    /** El cliente reintenta la verificación de identidad (p. ej. tras un error de consulta). */
    @PostMapping("/clientes/me/identidad/verificar")
    @PreAuthorize("hasRole('CLIENTE')")
    public VerificacionIdentidadDto reintentarMiIdentidad(@Valid @RequestBody(required = false) ReintentoIdentidadRequest request) {
        return identidadService.verificar(clienteService.idClienteActual(), usuarioActual.usuario().getId(),
                request == null ? null : request.digitoVerificador());
    }

    /** Personal interno: verificaciones de un cliente. */
    @GetMapping("/clientes/{id}/verificaciones")
    @PreAuthorize("hasAnyRole('ANALISTA','APROBADOR','ADMIN')")
    public EstadoVerificacionesDto verificacionesDe(@PathVariable Long id) {
        return verificacionClienteService.estado(id);
    }

    /**
     * Analista o Administrador: confirma o rechaza la identidad revisando el documento original del cliente
     * (cuando no hay proveedor autorizado, o para resolver un caso pendiente o con error de consulta).
     */
    /** Administrador: ¿hay proveedor de identidad configurado y cuántas consultas quedan? */
    @GetMapping("/admin/identidad/estado")
    @PreAuthorize("hasRole('ADMIN')")
    public EstadoProveedorIdentidadDto estadoIdentidad() {
        return identidadService.estadoProveedor();
    }

    @PutMapping("/clientes/{id}/identidad/manual")
    @PreAuthorize("hasAnyRole('ANALISTA','ADMIN')")
    public VerificacionIdentidadDto verificacionManual(@PathVariable Long id,
                                                       @Valid @RequestBody VerificacionManualRequest request) {
        return identidadService.registrarManual(id, usuarioActual.usuario().getId(), request);
    }

    /** Analista o Administrador: vuelve a consultar la identidad de un cliente. */
    @PostMapping("/clientes/{id}/identidad/verificar")
    @PreAuthorize("hasAnyRole('ANALISTA','ADMIN')")
    public VerificacionIdentidadDto verificarIdentidad(@PathVariable Long id) {
        return identidadService.verificar(id, usuarioActual.usuario().getId());
    }
}
