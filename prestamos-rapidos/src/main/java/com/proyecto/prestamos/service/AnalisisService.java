package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.AnalisisDto;
import com.proyecto.prestamos.dto.AnalisisRequest;
import com.proyecto.prestamos.entity.Analisis;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.entity.enums.Recomendacion;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.exception.TransicionEstadoInvalidaException;
import com.proyecto.prestamos.repository.AnalisisRepository;
import com.proyecto.prestamos.repository.EvaluacionRiesgoRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Observaciones y recomendación del analista (RF12, RF13, RF14, RF31). */
@Service
@RequiredArgsConstructor
public class AnalisisService {

    private final SolicitudService solicitudService;
    private final AnalisisRepository analisisRepository;
    private final EvaluacionRiesgoRepository evaluacionRepository;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;
    private final DocumentoService documentoService;

    @Transactional
    public AnalisisDto registrar(Long solicitudId, AnalisisRequest request) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        EstadoSolicitud estado = s.getEstado();
        if (estado != EstadoSolicitud.EN_EVALUACION && estado != EstadoSolicitud.OBSERVADA) {
            throw new TransicionEstadoInvalidaException(
                    "El análisis solo se registra en solicitudes EN_EVALUACION u OBSERVADA (estado actual: " + estado + ")");
        }
        if (evaluacionRepository.findFirstBySolicitudIdOrderByFechaEvaluacionDesc(solicitudId).isEmpty()) {
            throw new TransicionEstadoInvalidaException("Primero debe ejecutar la evaluación de riesgo");
        }
        // RF31: no se recomienda un crédito sin verificar ingreso (boleta) y domicilio (recibo de luz)
        if (request.recomendacion() == Recomendacion.RECOMENDAR && !documentoService.todosValidados(solicitudId)) {
            throw new ConflictoException("DOCUMENTOS_NO_VALIDADOS",
                    "Para recomendar, la boleta de pago y el recibo de luz deben estar VALIDADOS");
        }

        EstadoSolicitud destino = switch (request.recomendacion()) {
            case RECOMENDAR -> EstadoSolicitud.RECOMENDADA;
            case NO_RECOMENDAR -> EstadoSolicitud.NO_RECOMENDADA;
            case OBSERVAR -> EstadoSolicitud.OBSERVADA;
        };
        solicitudService.cambiarEstado(s, destino);

        Analisis a = new Analisis();
        a.setSolicitud(s);
        a.setAnalista(usuarioActual.usuario());
        a.setRecomendacion(request.recomendacion());
        a.setObservaciones(request.observaciones().trim());
        a = analisisRepository.save(a);

        auditoria.registrar("RECOMENDACION_ANALISTA", "SolicitudPrestamo", s.getId(),
                request.recomendacion() + " en " + Codigos.solicitud(s.getId(), s.getFechaSolicitud())
                        + " -> " + destino);
        return mapper.analisis(a);
    }
}
