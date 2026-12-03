package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.exception.AccesoDenegadoException;
import com.proyecto.prestamos.dto.DecisionDto;
import com.proyecto.prestamos.dto.DecisionRequest;
import com.proyecto.prestamos.entity.DecisionComite;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.entity.enums.TipoDecision;
import com.proyecto.prestamos.exception.TransicionEstadoInvalidaException;
import com.proyecto.prestamos.repository.DecisionComiteRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decisión del comité o de Gerencia según el RANGO de montos (RF15, RF16, RF17).
 * Comité (Aprobador): desde el monto mínimo hasta app.comite.monto-maximo. Gerencia (Administrador): por encima.
 * RECOMENDADA -> APROBADA o RECHAZADA; NO_RECOMENDADA -> solo RECHAZADA.
 */
@Service
@RequiredArgsConstructor
public class ComiteService {

    private final SolicitudService solicitudService;
    private final DecisionComiteRepository decisionRepository;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;
    private final PoliticaCredito politica;

    @Transactional
    public DecisionDto decidir(Long solicitudId, DecisionRequest request) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        if (s.getEstado() != EstadoSolicitud.RECOMENDADA && s.getEstado() != EstadoSolicitud.NO_RECOMENDADA) {
            throw new TransicionEstadoInvalidaException(
                    "El comité solo decide solicitudes RECOMENDADA o NO_RECOMENDADA (estado actual: " + s.getEstado() + ")");
        }
        // Rango del comité: cada nivel solo decide los montos que le corresponden
        PoliticaCredito.NivelAprobacion nivel = politica.nivelAprobacion(s.getMonto());
        boolean autorizado = nivel == PoliticaCredito.NivelAprobacion.COMITE
                ? usuarioActual.tieneRol(Rol.APROBADOR) : usuarioActual.tieneRol(Rol.ADMIN);
        if (!autorizado) {
            throw new AccesoDenegadoException("La solicitud por S/ " + s.getMonto() + " corresponde a " + nivel.getDescripcion()
                    + ". Rango del comité: S/ " + politica.getComiteMontoMinimo() + " a S/ " + politica.getComiteMontoMaximo());
        }
        if (s.getEstado() == EstadoSolicitud.NO_RECOMENDADA && request.decision() == TipoDecision.APROBADA) {
            throw new TransicionEstadoInvalidaException("Una solicitud NO_RECOMENDADA solo puede rechazarse");
        }
        EstadoSolicitud destino = request.decision() == TipoDecision.APROBADA
                ? EstadoSolicitud.APROBADA : EstadoSolicitud.RECHAZADA;
        solicitudService.cambiarEstado(s, destino);

        DecisionComite d = new DecisionComite();
        d.setSolicitud(s);
        d.setAprobador(usuarioActual.usuario());
        d.setDecision(request.decision());
        d.setJustificacion(request.justificacion().trim());
        d = decisionRepository.save(d);

        auditoria.registrar(request.decision() == TipoDecision.APROBADA ? "APROBACION" : "RECHAZO",
                "SolicitudPrestamo", s.getId(),
                nivel.getDescripcion() + ": " + request.decision() + " de " + Codigos.solicitud(s.getId(), s.getFechaSolicitud()));
        return mapper.decision(d);
    }
}
