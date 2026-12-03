package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.FiltroUsuarios;
import com.proyecto.prestamos.validacion.FiltroUsuariosValidator;
import com.proyecto.prestamos.validacion.UsuarioValidator;
import com.proyecto.prestamos.validacion.Validadores;
import org.springframework.web.bind.WebDataBinder;
import com.proyecto.prestamos.dto.*;
import com.proyecto.prestamos.service.AdminService;
import com.proyecto.prestamos.service.AuditoriaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Panel del administrador (RF23, RF24, RF25). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final com.proyecto.prestamos.service.GananciasService gananciasService;
    private final AuditoriaService auditoriaService;
    private final UsuarioValidator usuarioValidator;
    private final FiltroUsuariosValidator filtroUsuariosValidator;

    /**
     * Spring Validator: se registran los validadores de este controlador. Se ejecutan junto con
     * las anotaciones (@NotNull, @Size...) cuando el parámetro lleva @Valid.
     */
    @InitBinder
    protected void initBinder(WebDataBinder binder) {
        Validadores.registrar(binder, usuarioValidator, filtroUsuariosValidator);
    }

    @GetMapping("/resumen")
    public ResumenAdminDto resumen() {
        return adminService.resumen();
    }

    /** Ganancias del negocio (intereses) de los préstamos desembolsados en el rango de fechas (opcional). */
    @GetMapping("/ganancias")
    public com.proyecto.prestamos.dto.GananciasDto ganancias(
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate desde,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate hasta) {
        return gananciasService.calcular(desde, hasta);
    }

    @GetMapping("/usuarios")
    public List<UsuarioDto> usuarios(@Valid @ModelAttribute FiltroUsuarios filtro) {
        return adminService.listarUsuarios(filtro);
    }

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto crearUsuario(@Valid @RequestBody UsuarioRequest request) {
        return adminService.crearUsuario(request);
    }

    @PutMapping("/usuarios/{id}")
    public UsuarioDto actualizarUsuario(@PathVariable Long id, @Valid @RequestBody UsuarioRequest request) {
        return adminService.actualizarUsuario(id, request);
    }

    @GetMapping("/roles")
    public List<RolDto> roles() {
        return adminService.listarRoles();
    }

    @GetMapping("/auditoria")
    public PaginaDto<AuditoriaDto> auditoria(@RequestParam(required = false) String usuario,
                                             @RequestParam(defaultValue = "0") int pagina,
                                             @RequestParam(defaultValue = "20") int tamanio) {
        return auditoriaService.listar(usuario, pagina, tamanio);
    }
}
