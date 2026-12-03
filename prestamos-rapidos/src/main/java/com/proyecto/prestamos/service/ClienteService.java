package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.CuentaDesembolsoRequest;
import com.proyecto.prestamos.util.peru.CciPeru;
import com.proyecto.prestamos.util.peru.UbicacionPeru;
import com.proyecto.prestamos.dto.*;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.exception.ApiException;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.repository.ClienteRepository;
import com.proyecto.prestamos.repository.SolicitudPrestamoRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Datos del cliente (RF03) y búsqueda por DNI del analista. */
@Service
@RequiredArgsConstructor
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final SolicitudPrestamoRepository solicitudRepository;
    private final SbsService sbsService;
    private final BuroService buroService;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;

    /** Busca un cliente por DNI (usado por analista, aprobador y administrador). */
    @Transactional(readOnly = true)
    public ClienteDto buscarClientePorDni(String dni) {
        Cliente cliente = obtenerPorDni(dni);
        auditoria.registrar("CONSULTA_CLIENTE", "Cliente", cliente.getId(), "Consulta de cliente por DNI " + dni);
        return mapper.cliente(cliente);
    }

    /**
     * Pantalla del analista: datos del cliente + SBS + Buró + solicitudes.
     * Si falta un reporte simulado, se informa el motivo sin cortar la consulta.
     */
    @Transactional(readOnly = true)
    public ConsultaClienteDto consultarPorDni(String dni) {
        ClienteDto cliente = buscarClientePorDni(dni);

        ConsultaSbsDto sbs = null;
        String sbsMensaje = null;
        try {
            sbs = sbsService.consultarPorDni(dni);
            auditoria.registrar("CONSULTA_SBS", "Cliente", cliente.id(), "Consulta SBS simulada del DNI " + dni);
        } catch (ApiException e) {
            sbsMensaje = e.getMessage();
        }

        ConsultaBuroDto buro = null;
        String buroMensaje = null;
        try {
            buro = buroService.consultarPorDni(dni);
            auditoria.registrar("CONSULTA_BURO", "Cliente", cliente.id(), "Consulta Buró simulada del DNI " + dni);
        } catch (ApiException e) {
            buroMensaje = e.getMessage();
        }

        List<SolicitudDto> solicitudes = solicitudRepository.findByClienteUsuarioDniOrderByFechaSolicitudDesc(dni)
                .stream().map(mapper::solicitud).toList();

        return new ConsultaClienteDto(cliente, sbs, sbsMensaje, buro, buroMensaje, solicitudes);
    }

    public Cliente obtenerPorDni(String dni) {
        validarDni(dni);
        return clienteRepository.findByUsuarioDni(dni)
                .orElseThrow(() -> new RecursoNoEncontradoException("CLIENTE_NO_ENCONTRADO",
                        "No existe un cliente registrado con DNI " + dni));
    }

    /** Perfil del cliente autenticado. */
    public Long idClienteActual() {
        return clienteActual().getId();
    }

    public Cliente clienteActual() {
        Long idUsuario = usuarioActual.usuario().getId();
        return clienteRepository.findByUsuarioId(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoException("PERFIL_CLIENTE_NO_ENCONTRADO",
                        "El usuario autenticado no tiene perfil de cliente"));
    }

    @Transactional(readOnly = true)
    public ClienteDto miPerfil() {
        return mapper.cliente(clienteActual());
    }

    /** RF03: el cliente solo actualiza sus datos de contacto e ingreso. */
    @Transactional
    public ClienteDto actualizarMiPerfil(ActualizarPerfilRequest request) {
        Cliente cliente = clienteActual();
        cliente.setCelular(request.celular());
        cliente.setDireccion(request.direccion());
        cliente.setOcupacion(request.ocupacion());
        cliente.setIngresoMensual(request.ingresoMensual());
        cliente.setDepartamento(UbicacionPeru.departamento(request.departamento()).orElse(request.departamento()));
        cliente.setProvincia(request.provincia());
        cliente.setDistrito(request.distrito());
        auditoria.registrar("PERFIL_ACTUALIZADO", "Cliente", cliente.getId(), "El cliente actualizó sus datos");
        return mapper.cliente(cliente);
    }

    /** Cuenta peruana en soles para el desembolso (pasarela de pagos). Se guarda normalizada, se muestra enmascarada. */
    @Transactional
    public ClienteDto registrarCuentaDesembolso(CuentaDesembolsoRequest request) {
        Cliente cliente = clienteActual();
        String cci = CciPeru.normalizar(request.cci());
        CciPeru.error(cci).ifPresent(m -> {
            throw new DatosInvalidosException("CCI_INVALIDO", m);
        });
        cliente.setCciDesembolso(cci);
        cliente.setFechaRegistroCuenta(java.time.LocalDateTime.now());
        auditoria.registrar("CUENTA_DESEMBOLSO_REGISTRADA", "Cliente", cliente.getId(),
                CciPeru.entidad(cci).orElse("") + " " + CciPeru.enmascarar(cci));
        return mapper.cliente(cliente);
    }

    private void validarDni(String dni) {
        if (dni == null || !dni.matches("\\d{8}")) {
            throw new DatosInvalidosException("DNI_INVALIDO", "El DNI debe tener 8 dígitos numéricos");
        }
    }
}
