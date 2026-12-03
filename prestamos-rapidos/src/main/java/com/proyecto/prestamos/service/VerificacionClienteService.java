package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.DocumentoDto;
import com.proyecto.prestamos.dto.EstadoVerificacionesDto;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.repository.ClienteRepository;
import com.proyecto.prestamos.repository.SolicitudPrestamoRepository;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Vista consolidada de las tres verificaciones del cliente, sin mezclar sus estados. */
@Service
@RequiredArgsConstructor
public class VerificacionClienteService {

    private final ClienteRepository clienteRepository;
    private final SolicitudPrestamoRepository solicitudRepository;
    private final VerificacionIdentidadService identidadService;
    private final DocumentoService documentoService;
    private final ClienteService clienteService;

    @Transactional(readOnly = true)
    public EstadoVerificacionesDto delClienteActual() {
        return estado(clienteService.clienteActual().getId());
    }

    @Transactional(readOnly = true)
    public EstadoVerificacionesDto estado(Long clienteId) {
        Cliente c = clienteRepository.findWithUsuarioById(clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException("CLIENTE_NO_ENCONTRADO", "No existe el cliente"));
        List<SolicitudPrestamo> solicitudes = solicitudRepository.findByClienteIdOrderByFechaSolicitudDesc(clienteId);
        SolicitudPrestamo ultima = solicitudes.isEmpty() ? null : solicitudes.get(0);
        List<DocumentoDto> docs = ultima == null ? List.of() : documentoService.listarDto(ultima.getId());

        return new EstadoVerificacionesDto(identidadService.ultima(clienteId), identidadService.historial(clienteId),
                estadoDocumento(docs, TipoDocumento.BOLETA_PAGO, c.getIngresoMensual() != null),
                estadoDocumento(docs, TipoDocumento.RECIBO_SERVICIO, c.getDireccion() != null && !c.getDireccion().isBlank()),
                c.getDireccion(),
                ultima == null ? null : Codigos.solicitud(ultima.getId(), ultima.getFechaSolicitud()),
                ultima == null ? null : ultima.getId(), docs);
    }

    private static String estadoDocumento(List<DocumentoDto> docs, TipoDocumento tipo, boolean declarado) {
        return docs.stream().filter(d -> d.tipo().equals(tipo.name())).findFirst()
                .map(d -> switch (d.estado()) {
                    case "VALIDADO" -> "VERIFICADO";
                    case "PENDIENTE" -> "EN_REVISION";
                    default -> "OBSERVADO";
                })
                .orElse(declarado ? "DECLARADO" : "SIN_DATOS");
    }
}
