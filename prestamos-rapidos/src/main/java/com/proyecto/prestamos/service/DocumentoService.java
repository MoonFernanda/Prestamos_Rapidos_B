package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.DatosDocumentoRequest;
import com.proyecto.prestamos.dto.DocumentoDto;
import com.proyecto.prestamos.dto.RevisionDocumentoDto;
import com.proyecto.prestamos.dto.VerificacionDocumentoRequest;
import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.RevisionDocumento;
import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.exception.*;
import com.proyecto.prestamos.repository.DocumentoSolicitudRepository;
import com.proyecto.prestamos.repository.RevisionDocumentoRepository;
import com.proyecto.prestamos.repository.SolicitudPrestamoRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Documentos de sustento de la solicitud (RF29-RF31):
 * boleta de pago (ingresos) y recibo de luz, agua o gas (domicilio).
 * El cliente los adjunta y declara sus datos; un revisor (Analista o Administrador) los valida,
 * rechaza o pide información adicional. Cada cambio queda en revisiones_documento.
 */
@Service
@RequiredArgsConstructor
public class DocumentoService {

    /** Estados de la solicitud en los que los documentos todavía pueden revisarse o reemplazarse. */
    private static final Set<EstadoSolicitud> ESTADOS_EDITABLES =
            EnumSet.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.EN_EVALUACION, EstadoSolicitud.OBSERVADA,
                    EstadoSolicitud.APROBADA);   // APROBADA: falta validar documentos antes del desembolso

    /** Estados del documento que el cliente puede corregir. */
    private static final Set<EstadoDocumento> CORREGIBLES_POR_CLIENTE =
            EnumSet.of(EstadoDocumento.PENDIENTE, EstadoDocumento.RECHAZADO, EstadoDocumento.REQUIERE_INFORMACION);

    private final DocumentoSolicitudRepository documentoRepository;
    private final RevisionDocumentoRepository revisionRepository;
    private final SolicitudPrestamoRepository solicitudRepository;
    private final AlmacenamientoArchivosService almacenamiento;
    private final EvaluadorDocumentos evaluador;
    private final AuditoriaService auditoria;
    private final UsuarioActual usuarioActual;

    /** Contenido de un documento para enviarlo al navegador. */
    public record ArchivoDescarga(byte[] contenido, String tipoContenido, String nombre) {
    }

    // ------------------------------------------------------------------ alta

    /** Guarda el archivo y su registro; si la transacción se revierte, el archivo se borra. */
    @Transactional
    public DocumentoSolicitud adjuntar(SolicitudPrestamo s, TipoDocumento tipo,
                                       AlmacenamientoArchivosService.ArchivoValidado archivo) {
        return adjuntar(s, tipo, archivo, null);
    }

    @Transactional
    public DocumentoSolicitud adjuntar(SolicitudPrestamo s, TipoDocumento tipo,
                                       AlmacenamientoArchivosService.ArchivoValidado archivo,
                                       DatosDocumentoRequest datos) {
        String relativo = almacenamiento.guardar(s.getId(), archivo);
        alRevertir(() -> almacenamiento.eliminar(relativo));

        DocumentoSolicitud d = new DocumentoSolicitud();
        d.setSolicitud(s);
        d.setTipo(tipo);
        asignarArchivo(d, archivo, relativo);
        d.setEstadoVerificacion(EstadoDocumento.PENDIENTE);
        aplicarDatos(d, datos);
        d = documentoRepository.save(d);
        registrarRevision(d, null, EstadoDocumento.PENDIENTE, "Documento cargado", null);

        auditoria.registrar("DOCUMENTO_SUBIDO", "DocumentoSolicitud", d.getId(),
                tipo.getDescripcion() + " adjuntado a " + Codigos.solicitud(s.getId(), s.getFechaSolicitud()));
        return d;
    }

    // ------------------------------------------------------------------ consulta

    /** Documentos con sus reglas evaluadas (se usa dentro de otras transacciones). */
    @Transactional(readOnly = true)
    public List<DocumentoDto> listarDto(Long solicitudId) {
        return documentoRepository.findBySolicitudIdOrderByTipoAsc(solicitudId).stream().map(this::dto).toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentoDto> listar(Long solicitudId) {
        verificarAcceso(obtenerSolicitud(solicitudId));
        return listarDto(solicitudId);
    }

    @Transactional(readOnly = true)
    public List<RevisionDocumentoDto> revisiones(Long documentoId) {
        DocumentoSolicitud d = obtener(documentoId);
        verificarAcceso(d.getSolicitud());
        return revisionRepository.findByDocumentoIdOrderByFechaDesc(documentoId).stream()
                .map(r -> new RevisionDocumentoDto(r.getId(),
                        r.getEstadoAnterior() == null ? null : r.getEstadoAnterior().name(),
                        r.getEstadoNuevo().name(), r.getMotivo(), r.getAlertas(),
                        r.getRevisor() == null ? "Cliente" : r.getRevisor().getNombreCompleto(), r.getFecha()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ArchivoDescarga descargar(Long documentoId) {
        DocumentoSolicitud d = obtener(documentoId);
        verificarAcceso(d.getSolicitud());
        if (d.getFechaEliminacionArchivo() != null) {
            throw new ApiException(HttpStatus.GONE, "ARCHIVO_ELIMINADO",
                    "El archivo fue eliminado por la política de conservación de documentos");
        }
        // Registro de acceso del personal interno a documentos personales (sin contenido sensible)
        if (!usuarioActual.tieneRol(Rol.CLIENTE)) {
            auditoria.registrar("DOCUMENTO_CONSULTADO", "DocumentoSolicitud", d.getId(), d.getTipo().getDescripcion());
        }
        return new ArchivoDescarga(almacenamiento.leer(d.getNombreAlmacenado()), d.getTipoContenido(), d.getNombreOriginal());
    }

    // ------------------------------------------------------------------ revisión (Analista / Administrador)

    @Transactional
    public DocumentoDto verificar(Long documentoId, VerificacionDocumentoRequest req) {
        DocumentoSolicitud d = obtener(documentoId);
        SolicitudPrestamo s = d.getSolicitud();
        exigirEditable(s, "Los documentos solo se revisan antes del desembolso (PENDIENTE, EN_EVALUACION, OBSERVADA o APROBADA)");
        if (req.estado() == EstadoDocumento.PENDIENTE) {
            throw new DatosInvalidosException("ESTADO_DOCUMENTO_INVALIDO",
                    "El resultado debe ser VALIDADO, RECHAZADO o REQUIERE_INFORMACION");
        }
        aplicarDatos(d, req.datos());
        EvaluadorDocumentos.Evaluacion ev = evaluador.evaluar(d, LocalDate.now());
        guardarComparacion(d, ev);

        String observacion = req.observacion() == null ? "" : req.observacion().trim();
        if (req.estado() == EstadoDocumento.VALIDADO) {
            if (!ev.bloqueos().isEmpty()) {
                throw new ConflictoException("DOCUMENTO_NO_VALIDABLE",
                        "No se puede validar: " + String.join("; ", ev.bloqueos()));
            }
            if (ev.tieneObservaciones() && observacion.length() < 10) {
                throw new DatosInvalidosException("JUSTIFICACION_REQUERIDA",
                        "Hay alertas en este documento; justifique la validación (mínimo 10 caracteres): "
                                + String.join("; ", ev.alertas()));
            }
        } else if (observacion.length() < 10) {
            throw new DatosInvalidosException("OBSERVACION_REQUERIDA",
                    "Indique el motivo (mínimo 10 caracteres) para que el cliente pueda corregirlo");
        }

        EstadoDocumento anterior = d.getEstadoVerificacion();
        Usuario revisor = usuarioActual.usuario();
        d.setEstadoVerificacion(req.estado());
        d.setObservacion(observacion.isEmpty() ? null : observacion);
        d.setVerificador(revisor);
        d.setFechaVerificacion(LocalDateTime.now());
        registrarRevision(d, anterior, req.estado(), d.getObservacion(), unir(ev), revisor);

        auditoria.registrar("DOCUMENTO_" + req.estado().name(), "DocumentoSolicitud", d.getId(),
                d.getTipo().getDescripcion() + " de " + Codigos.solicitud(s.getId(), s.getFechaSolicitud()));
        return dto(d);
    }

    // ------------------------------------------------------------------ acciones del cliente

    /** El cliente declara o corrige los datos que figuran en su documento. */
    @Transactional
    public DocumentoDto declararDatos(Long solicitudId, TipoDocumento tipo, DatosDocumentoRequest datos) {
        SolicitudPrestamo s = obtenerSolicitud(solicitudId);
        verificarAcceso(s);
        exigirEditable(s, "Ya no se pueden modificar los documentos de esta solicitud");
        DocumentoSolicitud d = documentoRepository.findBySolicitudIdAndTipo(solicitudId, tipo)
                .orElseThrow(() -> new RecursoNoEncontradoException("DOCUMENTO_NO_ENCONTRADO",
                        "Primero adjunte el documento: " + tipo.getDescripcion()));
        if (!CORREGIBLES_POR_CLIENTE.contains(d.getEstadoVerificacion())) {
            throw new ConflictoException("DOCUMENTO_YA_VALIDADO", "El documento ya fue validado y no puede modificarse");
        }
        aplicarDatos(d, datos);
        volverAPendiente(d, "El cliente actualizó los datos del documento");
        auditoria.registrar("DOCUMENTO_DATOS_DECLARADOS", "DocumentoSolicitud", d.getId(), tipo.getDescripcion());
        return dto(d);
    }

    /** El cliente sube un archivo nuevo para un documento rechazado, observado o faltante. */
    @Transactional
    public DocumentoDto reemplazar(Long solicitudId, TipoDocumento tipo, MultipartFile archivo, DatosDocumentoRequest datos) {
        SolicitudPrestamo s = obtenerSolicitud(solicitudId);
        verificarAcceso(s);
        exigirEditable(s, "Ya no se pueden cambiar los documentos de esta solicitud");
        AlmacenamientoArchivosService.ArchivoValidado validado = almacenamiento.validar(archivo, tipo.getDescripcion());

        DocumentoSolicitud d = documentoRepository.findBySolicitudIdAndTipo(solicitudId, tipo).orElse(null);
        if (d == null) {
            return dto(adjuntar(s, tipo, validado, datos));
        }
        if (d.getEstadoVerificacion() != EstadoDocumento.RECHAZADO
                && d.getEstadoVerificacion() != EstadoDocumento.REQUIERE_INFORMACION) {
            throw new ConflictoException("DOCUMENTO_NO_REEMPLAZABLE",
                    "Solo se reemplaza un documento rechazado o con información requerida");
        }
        String anterior = d.getNombreAlmacenado();
        String nuevo = almacenamiento.guardar(s.getId(), validado);
        alRevertir(() -> almacenamiento.eliminar(nuevo));
        alConfirmar(() -> almacenamiento.eliminarSeguro(anterior));

        asignarArchivo(d, validado, nuevo);
        d.setFechaSubida(LocalDateTime.now());
        d.setFechaEliminacionArchivo(null);
        aplicarDatos(d, datos);
        volverAPendiente(d, "El cliente reemplazó el archivo");

        auditoria.registrar("DOCUMENTO_REEMPLAZADO", "DocumentoSolicitud", d.getId(),
                tipo.getDescripcion() + " reemplazado en " + Codigos.solicitud(s.getId(), s.getFechaSolicitud()));
        return dto(d);
    }

    /** true si la solicitud tiene boleta y recibo, ambos VALIDADOS (RF31). */
    @Transactional(readOnly = true)
    public boolean todosValidados(Long solicitudId) {
        List<DocumentoSolicitud> docs = documentoRepository.findBySolicitudIdOrderByTipoAsc(solicitudId);
        for (TipoDocumento tipo : TipoDocumento.values()) {
            if (docs.stream().noneMatch(x -> x.getTipo() == tipo && x.getEstadoVerificacion() == EstadoDocumento.VALIDADO)) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ apoyo

    public DocumentoDto dto(DocumentoSolicitud d) {
        EvaluadorDocumentos.Evaluacion ev = evaluador.evaluar(d, LocalDate.now());
        return new DocumentoDto(d.getId(), d.getTipo().name(), d.getTipo().getDescripcion(), d.getTipo().getFinalidad(),
                d.getNombreOriginal(), d.getTipoContenido(), d.getTamanioBytes(),
                d.getEstadoVerificacion().name(), d.getObservacion(),
                d.getVerificador() != null ? d.getVerificador().getNombreCompleto() : null,
                d.getFechaSubida(), d.getFechaVerificacion(),
                d.getTipoServicio() == null ? null : d.getTipoServicio().name(), d.getFechaEmision(), d.getPeriodo(),
                d.getEmpleador(), d.getMontoDocumento(), d.getTitularDocumento(), d.getDireccionDocumento(),
                ev.titularEsCliente() != null ? ev.titularEsCliente() : d.getTitularEsCliente(), d.getParentescoTitular(),
                ev.coincidencia() == null ? null : ev.coincidencia().name(), ev.similitud(),
                d.getFechaEliminacionArchivo() == null, ev.bloqueos(), ev.alertas());
    }

    private void aplicarDatos(DocumentoSolicitud d, DatosDocumentoRequest x) {
        if (x == null) {
            return;
        }
        if (d.getTipo() == TipoDocumento.RECIBO_SERVICIO) {
            if (x.tipoServicio() != null) d.setTipoServicio(x.tipoServicio());
            if (x.direccionDocumento() != null) d.setDireccionDocumento(limpiar(x.direccionDocumento()));
            // Al informar el titular se recalcula si es el cliente (null = lo deduce el sistema por el nombre)
            if (x.titularDocumento() != null || x.titularEsCliente() != null) d.setTitularEsCliente(x.titularEsCliente());
            if (x.parentescoTitular() != null) d.setParentescoTitular(limpiar(x.parentescoTitular()));
        } else {
            if (x.periodo() != null) d.setPeriodo(limpiar(x.periodo()));
            if (x.empleador() != null) d.setEmpleador(limpiar(x.empleador()));
            if (x.montoDocumento() != null) d.setMontoDocumento(x.montoDocumento());
        }
        if (x.fechaEmision() != null) d.setFechaEmision(x.fechaEmision());
        if (x.titularDocumento() != null) d.setTitularDocumento(limpiar(x.titularDocumento()));
    }

    private void guardarComparacion(DocumentoSolicitud d, EvaluadorDocumentos.Evaluacion ev) {
        d.setCoincidenciaDireccion(ev.coincidencia());
        d.setSimilitudDireccion(ev.similitud());
        if (d.getTitularEsCliente() == null && ev.titularEsCliente() != null && d.getTipo() == TipoDocumento.RECIBO_SERVICIO) {
            d.setTitularEsCliente(ev.titularEsCliente());
        }
    }

    private void volverAPendiente(DocumentoSolicitud d, String motivo) {
        EstadoDocumento anterior = d.getEstadoVerificacion();
        d.setEstadoVerificacion(EstadoDocumento.PENDIENTE);
        d.setVerificador(null);
        d.setFechaVerificacion(null);
        if (anterior != EstadoDocumento.PENDIENTE) {
            registrarRevision(d, anterior, EstadoDocumento.PENDIENTE, motivo, null);
        }
    }

    private void registrarRevision(DocumentoSolicitud d, EstadoDocumento anterior, EstadoDocumento nuevo,
                                   String motivo, String alertas) {
        registrarRevision(d, anterior, nuevo, motivo, alertas, null);
    }

    private void registrarRevision(DocumentoSolicitud d, EstadoDocumento anterior, EstadoDocumento nuevo,
                                   String motivo, String alertas, Usuario revisor) {
        RevisionDocumento r = new RevisionDocumento();
        r.setDocumento(d);
        r.setEstadoAnterior(anterior);
        r.setEstadoNuevo(nuevo);
        r.setMotivo(motivo);
        r.setAlertas(alertas == null || alertas.length() <= 1000 ? alertas : alertas.substring(0, 1000));
        r.setRevisor(revisor);
        revisionRepository.save(r);
    }

    private static String unir(EvaluadorDocumentos.Evaluacion ev) {
        return ev.alertas().isEmpty() ? null : String.join(" | ", ev.alertas());
    }

    private static void asignarArchivo(DocumentoSolicitud d, AlmacenamientoArchivosService.ArchivoValidado a, String relativo) {
        d.setNombreOriginal(a.nombreOriginal());
        d.setNombreAlmacenado(relativo);
        d.setTipoContenido(a.tipoContenido());
        d.setTamanioBytes((long) a.contenido().length);
        d.setHashSha256(a.sha256());
    }

    private static String limpiar(String s) {
        String t = s.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    private void exigirEditable(SolicitudPrestamo s, String mensaje) {
        if (!ESTADOS_EDITABLES.contains(s.getEstado())) {
            throw new TransicionEstadoInvalidaException(mensaje + " (estado actual: " + s.getEstado() + ")");
        }
    }

    private SolicitudPrestamo obtenerSolicitud(Long id) {
        return solicitudRepository.findWithClienteById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("SOLICITUD_NO_ENCONTRADA",
                        "No existe la solicitud con id " + id));
    }

    private DocumentoSolicitud obtener(Long id) {
        return documentoRepository.findWithSolicitudById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("DOCUMENTO_NO_ENCONTRADO",
                        "No existe el documento con id " + id));
    }

    /** El cliente solo accede a los documentos de sus propias solicitudes. */
    private void verificarAcceso(SolicitudPrestamo s) {
        if (usuarioActual.tieneRol(Rol.CLIENTE)
                && !s.getCliente().getUsuario().getEmail().equalsIgnoreCase(usuarioActual.email())) {
            throw new AccesoDenegadoException("El documento no pertenece al cliente autenticado");
        }
    }

    private static void alRevertir(Runnable accion) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        accion.run();
                    }
                }
            });
        }
    }

    private static void alConfirmar(Runnable accion) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    accion.run();
                }
            });
        } else {
            accion.run();
        }
    }
}
