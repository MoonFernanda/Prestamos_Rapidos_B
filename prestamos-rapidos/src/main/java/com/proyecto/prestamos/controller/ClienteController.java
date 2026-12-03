package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.CuentaDesembolsoRequest;
import com.proyecto.prestamos.dto.ActualizarPerfilRequest;
import com.proyecto.prestamos.dto.ClienteDto;
import com.proyecto.prestamos.dto.ConsultaClienteDto;
import com.proyecto.prestamos.service.ClienteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;

    /** RF03: perfil propio. */
    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENTE')")
    public ClienteDto miPerfil() {
        return clienteService.miPerfil();
    }

    /** Cuenta peruana (CCI, soles) donde la pasarela abonará el préstamo. */
    @PutMapping("/me/cuenta-desembolso")
    @PreAuthorize("hasRole('CLIENTE')")
    public ClienteDto registrarCuentaDesembolso(@Valid @RequestBody CuentaDesembolsoRequest request) {
        return clienteService.registrarCuentaDesembolso(request);
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('CLIENTE')")
    public ClienteDto actualizarMiPerfil(@Valid @RequestBody ActualizarPerfilRequest request) {
        return clienteService.actualizarMiPerfil(request);
    }

    /** buscarClientePorDni: datos básicos del cliente. */
    @GetMapping("/dni/{dni}")
    @PreAuthorize("hasAnyRole('ANALISTA','APROBADOR','ADMIN')")
    public ClienteDto buscarPorDni(@PathVariable String dni) {
        return clienteService.buscarClientePorDni(dni);
    }

    /** Pantalla del analista: cliente + SBS + Buró + solicitudes. */
    @GetMapping("/dni/{dni}/consulta")
    @PreAuthorize("hasAnyRole('ANALISTA','APROBADOR','ADMIN')")
    public ConsultaClienteDto consultaCompleta(@PathVariable String dni) {
        return clienteService.consultarPorDni(dni);
    }
}
