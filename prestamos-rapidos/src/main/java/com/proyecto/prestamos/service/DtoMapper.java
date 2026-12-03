package com.proyecto.prestamos.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.prestamos.dto.*;
import com.proyecto.prestamos.entity.*;
import com.proyecto.prestamos.entity.enums.EstadoCuota;
import com.proyecto.prestamos.entity.enums.EstadoPago;
import com.proyecto.prestamos.repository.EvaluacionRiesgoRepository;
import com.proyecto.prestamos.repository.PagoRepository;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Convierte entidades en DTOs. Se usa dentro de transacciones de los services
 * (open-in-view está desactivado), así las relaciones LAZY se cargan sin error.
 */
@Component
@RequiredArgsConstructor
public class DtoMapper {

    public static final String AVISO_SIMULACION =
            "Simulación académica: no representa una evaluación crediticia real.";

    private final ObjectMapper objectMapper;
    private final EvaluacionRiesgoRepository evaluacionRepository;
    private final PagoRepository pagoRepository;

    public UsuarioDto usuario(Usuario u) {
        return new UsuarioDto(u.getId(), Codigos.usuario(u.getId()), u.getDni(), u.getNombres(),
                u.getApellidos(), u.getEmail(), u.getRol().getNombre(), u.isActivo(),
                u.getUltimoAcceso(), u.getFechaCreacion());
    }

    public ClienteDto cliente(Cliente c) {
        Usuario u = c.getUsuario();
        return new ClienteDto(c.getId(), Codigos.cliente(c.getId()), u.getDni(), u.getNombres(),
                u.getApellidos(), u.getEmail(), c.getCelular(), c.getDireccion(), c.getOcupacion(),
                c.getIngresoMensual(), c.isConsentimientoDatos(), c.getFechaRegistro(), u.getUltimoAcceso(),
                c.getDepartamento(), c.getProvincia(), c.getDistrito(),
                c.getDepartamento() == null ? null : com.proyecto.prestamos.util.peru.UbicacionPeru.PAIS,
                c.getCciDesembolso() == null ? null
                        : com.proyecto.prestamos.util.peru.CciPeru.entidad(c.getCciDesembolso()).orElse("Entidad no reconocida"),
                c.getCciDesembolso() == null ? null : com.proyecto.prestamos.util.peru.CciPeru.enmascarar(c.getCciDesembolso()));
    }

    public SolicitudDto solicitud(SolicitudPrestamo s) {
        Optional<EvaluacionRiesgo> ev = evaluacionRepository.findFirstBySolicitudIdOrderByFechaEvaluacionDesc(s.getId());
        Usuario u = s.getCliente().getUsuario();
        return new SolicitudDto(s.getId(), Codigos.solicitud(s.getId(), s.getFechaSolicitud()),
                s.getCliente().getId(), u.getDni(), u.getNombreCompleto(), s.getMonto(), s.getPlazoMeses(),
                s.getMotivo(), s.getIngresoDeclarado(), s.getTasaEfectivaAnual(), s.getCuotaEstimada(),
                s.getEstado().name(), s.getFechaSolicitud(), s.getFechaActualizacion(),
                ev.map(e -> e.getNivelRiesgo().name()).orElse(null),
                ev.map(EvaluacionRiesgo::getPuntaje).orElse(null),
                s.getTipoIngresoEfectivo().name(), s.getTipoIngresoEfectivo().getDescripcion(), s.getIngresoParaPolitica(),
                s.getValorAval(),
                s.getAvalProductos().stream().map(a -> new ProductoAvalDto(a.getNombre(), a.getCantidad(), a.getValorUnitario())).toList());
    }

    public ReporteSbsResumenDto reporteSbs(ReporteSbs r) {
        if (r == null) {
            return null;
        }
        return new ReporteSbsResumenDto(r.getId(), r.getCalificacion().name(),
                r.getCalificacion().getDescripcion(), r.getDeudaTotal(), r.getCreditosActivos(),
                r.getDiasAtraso(), r.getNumeroEntidades(), r.isSimulado(), r.getFechaConsulta());
    }

    public ReporteBuroResumenDto reporteBuro(ReporteBuro r) {
        if (r == null) {
            return null;
        }
        return new ReporteBuroResumenDto(r.getId(), r.getScore(), r.getNivelScore(), r.getSemaforoActual(),
                r.getDeudaTotal(), r.getDeudaImpaga(), r.getCreditosActivos(), r.getDiasAtraso(),
                r.isSimulado(), r.getFechaConsulta());
    }

    public EvaluacionDto evaluacion(EvaluacionRiesgo e) {
        List<ReglaDto> reglas = leerReglas(e.getDetalleReglas());
        int cumplidas = (int) reglas.stream().filter(ReglaDto::cumplida).count();
        SolicitudPrestamo s = e.getSolicitud();
        return new EvaluacionDto(e.getId(), s.getId(), Codigos.solicitud(s.getId(), s.getFechaSolicitud()),
                e.getNivelRiesgo().name(), e.getResultado().name(), e.getResultado().getEtiqueta(),
                e.getPuntaje(), e.getCuotaEstimada(), e.getCapacidadPago(), e.getRatioCuotaIngreso(),
                cumplidas, reglas.size(), reglas, reporteSbs(e.getReporteSbs()), reporteBuro(e.getReporteBuro()),
                e.getEvaluadoPor() != null ? e.getEvaluadoPor().getNombreCompleto() : null,
                e.getFechaEvaluacion(), AVISO_SIMULACION);
    }

    public AnalisisDto analisis(Analisis a) {
        return new AnalisisDto(a.getId(), a.getRecomendacion().name(), a.getObservaciones(),
                a.getAnalista().getNombreCompleto(), a.getFecha());
    }

    public DecisionDto decision(DecisionComite d) {
        if (d == null) {
            return null;
        }
        return new DecisionDto(d.getId(), d.getDecision().name(), d.getJustificacion(),
                d.getAprobador().getNombreCompleto(), d.getFecha());
    }

    public CuotaDto cuota(Cuota c) {
        String referencia = null;
        if (c.getEstado() == EstadoCuota.PAGADA && c.getId() != null) {
            referencia = pagoRepository.findFirstByCuotaIdAndEstadoOrderByFechaPagoDesc(c.getId(), EstadoPago.EXITOSO)
                    .map(Pago::getReferenciaExterna).orElse(null);
        }
        return new CuotaDto(c.getId(), c.getNumero(), c.getFechaVencimiento(), c.getMontoCapital(),
                c.getMontoInteres(), c.getMontoCuota(), c.getSaldoCapital(), c.getEstado().name(),
                c.getFechaPago(), referencia);
    }

    public PrestamoDto prestamo(Prestamo p, boolean incluirCuotas) {
        List<Cuota> cuotas = p.getCuotas();
        int pagadas = (int) cuotas.stream().filter(c -> c.getEstado() == EstadoCuota.PAGADA).count();
        BigDecimal saldo = cuotas.isEmpty()
                ? p.getMontoAprobado()
                : cuotas.stream().filter(c -> c.getEstado() != EstadoCuota.PAGADA)
                        .map(Cuota::getMontoCapital).reduce(BigDecimal.ZERO, BigDecimal::add);
        Optional<Cuota> proxima = cuotas.stream().filter(c -> c.getEstado() != EstadoCuota.PAGADA).findFirst();
        SolicitudPrestamo s = p.getSolicitud();
        Usuario u = s.getCliente().getUsuario();
        return new PrestamoDto(p.getId(), Codigos.prestamo(p.getId(), p.getFechaCreacion()), s.getId(),
                Codigos.solicitud(s.getId(), s.getFechaSolicitud()), u.getNombreCompleto(), u.getDni(),
                p.getMontoAprobado(), p.getTasaEfectivaAnual(), p.getPlazoMeses(), p.getCuotaMensual(),
                p.getEstado().name(), p.getReferenciaDesembolso(), p.getFechaDesembolso(), pagadas, saldo,
                proxima.map(Cuota::getMontoCuota).orElse(null),
                proxima.map(Cuota::getFechaVencimiento).orElse(null),
                incluirCuotas ? cuotas.stream().map(this::cuota).toList() : List.of());
    }

    public PagoDto pago(Pago p, String mensaje) {
        Cuota c = p.getCuota();
        Prestamo pr = c.getPrestamo();
        return new PagoDto(p.getId(), p.getReferenciaExterna(), c.getId(), c.getNumero(),
                Codigos.prestamo(pr.getId(), pr.getFechaCreacion()), p.getMonto(), p.getEstado().name(),
                p.getMedioPago(), p.getFechaPago(), mensaje);
    }

    public AuditoriaDto auditoria(Auditoria a) {
        return new AuditoriaDto(a.getId(), a.getFecha(), a.getUsuario(), a.getAccion(), a.getEntidad(),
                a.getEntidadId(), a.getDescripcion(), a.getIp());
    }

    private List<ReglaDto> leerReglas(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<ReglaDto>>() { });
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
