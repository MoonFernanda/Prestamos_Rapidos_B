package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.ValidacionDesembolsoDto;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.util.peru.CciPeru;
import com.proyecto.prestamos.dto.PrestamoDto;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.Cuota;
import com.proyecto.prestamos.entity.Prestamo;
import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoCuota;
import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.exception.AccesoDenegadoException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.exception.TransicionEstadoInvalidaException;
import com.proyecto.prestamos.repository.PrestamoRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.service.PasarelaPagosService.ResultadoPasarela;
import com.proyecto.prestamos.util.CalculadoraFinanciera;
import com.proyecto.prestamos.util.CalculadoraFinanciera.FilaCronograma;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Desembolso simulado y cronograma de cuotas (RF18, RF19, RF20). */
@Service
@RequiredArgsConstructor
public class PrestamoService {

    private final PrestamoRepository prestamoRepository;
    private final SolicitudService solicitudService;
    private final ClienteService clienteService;
    private final PasarelaPagosService pasarela;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;
    private final ValidacionDesembolsoService validacionDesembolso;


    /**
     * Crea el préstamo de una solicitud APROBADA y pide el desembolso a la pasarela simulada.
     * Si la pasarela falla, el préstamo queda DESEMBOLSO_FALLIDO y se puede reintentar.
     */
    @Transactional
    public PrestamoDto desembolsar(Long solicitudId) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        if (s.getEstado() != EstadoSolicitud.APROBADA) {
            throw new TransicionEstadoInvalidaException(
                    "Solo se desembolsan solicitudes APROBADA (estado actual: " + s.getEstado() + ")");
        }
        String codigo = Codigos.solicitud(s.getId(), s.getFechaSolicitud());

        // Validaciones de la pasarela: ubicación en el Perú, constancia de ingresos, domicilio y cuenta en soles
        ValidacionDesembolsoDto validacion = validacionDesembolso.validar(s);
        if (!validacion.apto()) {
            String faltan = validacion.requisitos().stream().filter(x -> !x.cumple())
                    .map(x -> x.descripcion() + ": " + x.detalle()).collect(java.util.stream.Collectors.joining(" | "));
            auditoria.registrar("DESEMBOLSO_BLOQUEADO", "SolicitudPrestamo", s.getId(), codigo + " · " + faltan);
            throw new ConflictoException("REQUISITOS_DESEMBOLSO", "No se puede desembolsar " + codigo + ". " + faltan);
        }

        Prestamo p = prestamoRepository.findBySolicitudId(solicitudId).orElseGet(() -> {
            Prestamo nuevo = new Prestamo();
            nuevo.setSolicitud(s);
            nuevo.setMontoAprobado(s.getMonto());
            nuevo.setTasaEfectivaAnual(s.getTasaEfectivaAnual());
            nuevo.setPlazoMeses(s.getPlazoMeses());
            nuevo.setCuotaMensual(s.getCuotaEstimada());
            nuevo.setEstado(EstadoPrestamo.PENDIENTE_DESEMBOLSO);
            return prestamoRepository.save(nuevo);
        });

        ResultadoPasarela r = pasarela.procesarDesembolso(p.getMontoAprobado(),
                s.getCliente().getCciDesembolso(), CciPeru.MONEDA);
        p.setReferenciaDesembolso(r.referencia());

        if (!r.exitoso()) {
            p.setEstado(EstadoPrestamo.DESEMBOLSO_FALLIDO);
            auditoria.registrar("DESEMBOLSO_FALLIDO", "Prestamo", p.getId(),
                    "PASARELA_FALLIDA en " + codigo + " ref. " + r.referencia() + " · " + r.mensaje());
            return mapper.prestamo(prestamoRepository.saveAndFlush(p), true);
        }

        p.setEstado(EstadoPrestamo.VIGENTE);
        p.setFechaDesembolso(LocalDateTime.now());
        List<FilaCronograma> filas = CalculadoraFinanciera.cronograma(p.getMontoAprobado(),
                p.getTasaEfectivaAnual(), p.getPlazoMeses(), LocalDate.now().plusMonths(1));
        for (FilaCronograma f : filas) {
            Cuota c = new Cuota();
            c.setNumero(f.numero());
            c.setFechaVencimiento(f.fechaVencimiento());
            c.setMontoCapital(f.capital());
            c.setMontoInteres(f.interes());
            c.setMontoCuota(f.cuota());
            c.setSaldoCapital(f.saldo());
            c.setEstado(EstadoCuota.PENDIENTE);
            p.agregarCuota(c);
        }
        solicitudService.cambiarEstado(s, EstadoSolicitud.DESEMBOLSADA);
        p = prestamoRepository.saveAndFlush(p);

        auditoria.registrar("DESEMBOLSO", "Prestamo", p.getId(),
                "Desembolso simulado de S/ " + p.getMontoAprobado() + " para " + codigo + " ref. " + r.referencia());
        return mapper.prestamo(p, true);
    }

    /** Cliente: sus préstamos. Administrador: todos. */
    @Transactional(readOnly = true)
    public List<PrestamoDto> listar() {
        if (usuarioActual.tieneRol(Rol.CLIENTE)) {
            Cliente c = clienteService.clienteActual();
            return prestamoRepository.findBySolicitudClienteIdOrderByFechaCreacionDesc(c.getId())
                    .stream().map(p -> mapper.prestamo(p, false)).toList();
        }
        return prestamoRepository.findAllByOrderByFechaCreacionDesc()
                .stream().map(p -> mapper.prestamo(p, false)).toList();
    }

    /** Detalle con cronograma de cuotas. */
    @Transactional(readOnly = true)
    public PrestamoDto detalle(Long id) {
        Prestamo p = prestamoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("PRESTAMO_NO_ENCONTRADO",
                        "No existe el préstamo con id " + id));
        if (usuarioActual.tieneRol(Rol.CLIENTE)
                && !p.getSolicitud().getCliente().getUsuario().getEmail().equalsIgnoreCase(usuarioActual.email())) {
            throw new AccesoDenegadoException("El préstamo no pertenece al cliente autenticado");
        }
        return mapper.prestamo(p, true);
    }
}
