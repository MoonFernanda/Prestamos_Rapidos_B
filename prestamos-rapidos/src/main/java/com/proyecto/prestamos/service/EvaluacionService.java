package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.Usuario;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.prestamos.dto.*;
import com.proyecto.prestamos.entity.EvaluacionRiesgo;
import com.proyecto.prestamos.entity.ReporteBuro;
import com.proyecto.prestamos.entity.ReporteSbs;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.CalificacionSbs;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.exception.TransicionEstadoInvalidaException;
import com.proyecto.prestamos.repository.EvaluacionRiesgoRepository;
import com.proyecto.prestamos.repository.ReporteBuroRepository;
import com.proyecto.prestamos.repository.ReporteSbsRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Flujo de evaluación (RF06, RF09, RF10, RF11):
 * DNI -> cliente -> SBS simulada -> Buró simulado -> capacidad de pago ->
 * ratio cuota/ingreso -> motor de reglas -> EvaluacionRiesgo guardada.
 */
@Service
@RequiredArgsConstructor
public class EvaluacionService {

    private final SolicitudService solicitudService;
    private final SbsService sbsService;
    private final BuroService buroService;
    private final RiskEngineService riskEngine;
    private final ReporteSbsRepository reporteSbsRepository;
    private final ReporteBuroRepository reporteBuroRepository;
    private final EvaluacionRiesgoRepository evaluacionRepository;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;
    private final ObjectMapper objectMapper;
    private final UsuarioSistemaService usuarioSistema;
    private final DecisionAutomaticaService decisionAutomatica;

    /** Evalúa verificando que el DNI corresponda a la solicitud. */
    @Transactional
    public EvaluacionDto evaluarRiesgo(String dni, Long solicitudId) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        if (!s.getCliente().getUsuario().getDni().equals(dni)) {
            throw new DatosInvalidosException("DNI_NO_COINCIDE",
                    "La solicitud " + solicitudId + " no pertenece al DNI " + dni);
        }
        return ejecutar(s, usuarioActual.usuario());
    }

    /** Evalúa usando el DNI del titular de la solicitud. */
    @Transactional
    public EvaluacionDto evaluarRiesgo(Long solicitudId) {
        return ejecutar(solicitudService.obtener(solicitudId), usuarioActual.usuario());
    }

    /**
     * Evaluación AUTOMÁTICA al crear la solicitud (la firma el usuario Sistema). Solo actúa sobre
     * solicitudes PENDIENTE. Si faltan datos de SBS/Buró lanza la excepción y la transacción se revierte.
     */
    @Transactional
    public void evaluarComoSistema(Long solicitudId) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        if (s.getEstado() == EstadoSolicitud.PENDIENTE) {
            ejecutar(s, usuarioSistema.obtener());
        }
    }

    @Transactional(readOnly = true)
    public EvaluacionDto ultimaEvaluacion(Long solicitudId) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        solicitudService.verificarAcceso(s);
        return evaluacionRepository.findFirstBySolicitudIdOrderByFechaEvaluacionDesc(solicitudId)
                .map(mapper::evaluacion)
                .orElseThrow(() -> new RecursoNoEncontradoException("EVALUACION_NO_ENCONTRADA",
                        "La solicitud todavía no tiene evaluación de riesgo"));
    }

    private EvaluacionDto ejecutar(SolicitudPrestamo s, Usuario evaluador) {
        EstadoSolicitud estado = s.getEstado();
        if (estado != EstadoSolicitud.PENDIENTE && estado != EstadoSolicitud.EN_EVALUACION
                && estado != EstadoSolicitud.OBSERVADA) {
            throw new TransicionEstadoInvalidaException(
                    "Solo se evalúan solicitudes PENDIENTE, EN_EVALUACION u OBSERVADA (estado actual: " + estado + ")");
        }
        String dni = s.getCliente().getUsuario().getDni();
        String codigo = Codigos.solicitud(s.getId(), s.getFechaSolicitud());

        // 1-2. Consultas simuladas
        ConsultaSbsDto sbs = sbsService.consultarPorDni(dni);
        auditoria.registrar(evaluador.getEmail(), "CONSULTA_SBS", "SolicitudPrestamo", s.getId(), "Consulta SBS simulada para " + codigo);
        ConsultaBuroDto buro = buroService.consultarPorDni(dni);
        auditoria.registrar(evaluador.getEmail(), "CONSULTA_BURO", "SolicitudPrestamo", s.getId(), "Consulta Buró simulada para " + codigo);

        // 3. Reportes asociados a la solicitud (RF09)
        CalificacionSbs calificacion = CalificacionSbs.valueOf(sbs.calificacion());
        ReporteSbs reporteSbs = new ReporteSbs();
        reporteSbs.setSolicitud(s);
        reporteSbs.setDni(dni);
        reporteSbs.setCalificacion(calificacion);
        reporteSbs.setDeudaTotal(sbs.deudaTotal());
        reporteSbs.setCreditosActivos(sbs.creditosActivos());
        reporteSbs.setDiasAtraso(sbs.diasAtraso());
        reporteSbs.setNumeroEntidades(sbs.numeroEntidades());
        reporteSbs.setJsonOrigen(sbs.jsonOrigen());
        reporteSbs.setSimulado(true);
        reporteSbs = reporteSbsRepository.save(reporteSbs);

        ReporteBuro reporteBuro = new ReporteBuro();
        reporteBuro.setSolicitud(s);
        reporteBuro.setDni(dni);
        reporteBuro.setScore(buro.score());
        reporteBuro.setNivelScore(buro.nivelScore());
        reporteBuro.setSemaforoActual(buro.semaforoActual());
        reporteBuro.setDeudaTotal(buro.deudaTotal());
        reporteBuro.setDeudaImpaga(buro.deudaImpaga());
        reporteBuro.setCreditosActivos(buro.creditosActivos());
        reporteBuro.setDiasAtraso(buro.diasAtraso());
        reporteBuro.setJsonOrigen(buro.jsonOrigen());
        reporteBuro.setSimulado(true);
        reporteBuro = reporteBuroRepository.save(reporteBuro);

        // 4. Motor de reglas
        ResultadoRiesgo r = riskEngine.evaluar(new DatosEvaluacion(calificacion, sbs.diasAtraso(),
                buro.diasAtraso(), buro.score(), sbs.deudaTotal(), s.getIngresoParaPolitica(), s.getCuotaEstimada()));

        // 5. Evaluación guardada
        EvaluacionRiesgo ev = new EvaluacionRiesgo();
        ev.setSolicitud(s);
        ev.setReporteSbs(reporteSbs);
        ev.setReporteBuro(reporteBuro);
        ev.setNivelRiesgo(r.nivel());
        ev.setResultado(r.resultado());
        ev.setPuntaje(r.puntaje());
        ev.setCuotaEstimada(s.getCuotaEstimada());
        ev.setCapacidadPago(r.capacidadPago());
        ev.setRatioCuotaIngreso(r.ratioCuotaIngreso());
        ev.setDetalleReglas(aJson(r));
        ev.setEvaluadoPor(evaluador);
        ev = evaluacionRepository.save(ev);

        // 6. Estado de la solicitud
        solicitudService.cambiarEstado(s, EstadoSolicitud.EN_EVALUACION);

        auditoria.registrar(evaluador.getEmail(), "EVALUACION_RIESGO", "SolicitudPrestamo", s.getId(),
                "Evaluación de " + codigo + ": " + r.nivel() + " (" + r.puntaje() + " pts) - "
                        + r.resultado().getEtiqueta());

        // 7. Decisión automática: rechazo por riesgo ALTO o aprobación de montos pequeños con sueldo suficiente
        decisionAutomatica.aplicar(s, r);
        return mapper.evaluacion(ev);
    }

    private String aJson(ResultadoRiesgo r) {
        try {
            return objectMapper.writeValueAsString(r.reglas());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo serializar el detalle de reglas", e);
        }
    }
}
