package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.ReglaDto;
import com.proyecto.prestamos.dto.ResultadoRiesgo;
import com.proyecto.prestamos.entity.DecisionComite;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.entity.enums.NivelRiesgo;
import com.proyecto.prestamos.entity.enums.TipoDecision;
import com.proyecto.prestamos.repository.DecisionComiteRepository;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Decisiones automáticas inmediatamente después de la evaluación de riesgo:
 *  1) RIESGO ALTO  -> RECHAZO automático (tiene prioridad sobre cualquier otra regla).
 *  2) Monto pequeño y sueldo suficiente (por defecto hasta S/ 500 con S/ 1,500 o más) -> APROBACIÓN automática.
 * En cualquier otro caso la solicitud sigue el flujo normal: analista -> comité / gerencia.
 * La aprobación automática no desembolsa: la pasarela sigue exigiendo boleta y recibo validados.
 */
@Service
@RequiredArgsConstructor
public class DecisionAutomaticaService {

    private final PoliticaCredito politica;
    private final DecisionComiteRepository decisionRepository;
    private final UsuarioSistemaService usuarioSistema;
    private final AuditoriaService auditoria;

    /** Debe llamarse dentro de la transacción de la evaluación, con la solicitud EN_EVALUACION. */
    @Transactional
    public Optional<TipoDecision> aplicar(SolicitudPrestamo s, ResultadoRiesgo r) {
        if (s.getEstado() != EstadoSolicitud.EN_EVALUACION) {
            return Optional.empty();
        }
        if (r.nivel() == NivelRiesgo.RIESGO_ALTO) {
            if (!politica.rechazoAutomaticoRiesgoAlto()) {
                return Optional.empty();
            }
            String motivos = r.reglas().stream().filter(x -> "DESFAVORABLE".equals(x.resultado()))
                    .map(ReglaDto::nombre).collect(Collectors.joining(", "));
            registrar(s, TipoDecision.RECHAZADA, "Rechazo automático por riesgo ALTO (" + r.puntaje()
                    + " puntos de riesgo). Reglas desfavorables: " + (motivos.isEmpty() ? "ver evaluación" : motivos) + ".");
            return Optional.of(TipoDecision.RECHAZADA);
        }
        if (s.getTipoIngresoEfectivo().esFormal() && politica.cumpleAprobacionAutomatica(s.getMonto(), s.getIngresoParaPolitica())) {
            registrar(s, TipoDecision.APROBADA, "Aprobación automática: monto de S/ " + s.getMonto()
                    + " (hasta S/ " + politica.getAutoMontoMaximo() + ") con sueldo mensual declarado de S/ "
                    + s.getIngresoParaPolitica() + " (mínimo S/ " + politica.getAutoIngresoMinimo() + ") y riesgo "
                    + r.nivel().name().replace("RIESGO_", "") + ". El desembolso requiere boleta y recibo validados.");
            return Optional.of(TipoDecision.APROBADA);
        }
        return Optional.empty();
    }

    private void registrar(SolicitudPrestamo s, TipoDecision tipo, String justificacion) {
        EstadoSolicitud destino = tipo == TipoDecision.APROBADA ? EstadoSolicitud.APROBADA : EstadoSolicitud.RECHAZADA;
        if (!s.getEstado().puedeCambiarA(destino)) {
            return;
        }
        s.setEstado(destino);
        DecisionComite d = new DecisionComite();
        d.setSolicitud(s);
        d.setAprobador(usuarioSistema.obtener());
        d.setDecision(tipo);
        d.setJustificacion(justificacion.length() <= 1000 ? justificacion : justificacion.substring(0, 1000));
        decisionRepository.save(d);
        auditoria.registrar(UsuarioSistemaService.EMAIL,
                tipo == TipoDecision.APROBADA ? "APROBACION_AUTOMATICA" : "RECHAZO_AUTOMATICO",
                "SolicitudPrestamo", s.getId(),
                Codigos.solicitud(s.getId(), s.getFechaSolicitud()) + " · " + justificacion);
    }
}
