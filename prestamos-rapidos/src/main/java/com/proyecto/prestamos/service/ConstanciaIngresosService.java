package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.repository.DocumentoSolicitudRepository;
import com.proyecto.prestamos.util.Codigos;
import com.proyecto.prestamos.util.PdfDemo;
import com.proyecto.prestamos.util.verificacion.ValidadorDni;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Constancia de ingresos verificados (PDF): resume la boleta de pago VALIDADA de una solicitud.
 * Incluye la huella SHA-256 del archivo original y un código de constancia para comprobar
 * que corresponde exactamente al documento que revisó el analista.
 */
@Service
@RequiredArgsConstructor
public class ConstanciaIngresosService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SolicitudService solicitudService;
    private final DocumentoSolicitudRepository documentoRepository;
    private final AuditoriaService auditoria;

    /** Constancia lista para descargar: contenido PDF y nombre del archivo. */
    public record Constancia(byte[] pdf, String nombreArchivo) {
    }

    @Transactional(readOnly = true)
    public Constancia generar(Long solicitudId) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        solicitudService.verificarAcceso(s);
        DocumentoSolicitud boleta = documentoRepository.findBySolicitudIdAndTipo(solicitudId, TipoDocumento.BOLETA_PAGO)
                .orElseThrow(() -> new ConflictoException("SIN_BOLETA", "La solicitud no tiene boleta de pago"));
        if (boleta.getEstadoVerificacion() != EstadoDocumento.VALIDADO) {
            throw new ConflictoException("BOLETA_NO_VALIDADA",
                    "La constancia se emite cuando el analista valida la boleta de pago (estado actual: "
                            + boleta.getEstadoVerificacion() + ")");
        }
        Cliente c = s.getCliente();
        Usuario u = c.getUsuario();
        String codigoSolicitud = Codigos.solicitud(s.getId(), s.getFechaSolicitud());
        String codigoConstancia = "CI-" + huella(s.getId() + "|" + boleta.getHashSha256() + "|" + boleta.getFechaVerificacion())
                .substring(0, 10).toUpperCase(Locale.ROOT);

        byte[] pdf = PdfDemo.generar("CONSTANCIA DE INGRESOS VERIFICADOS",
                "Crédito Ágil · Plataforma académica de préstamos (Perú)",
                "EMITIDA POR LA PLATAFORMA · ENTORNO ACADÉMICO · CÓDIGO " + codigoConstancia,
                List.of(
                        new String[]{"Cliente", u.getNombreCompleto().toUpperCase(Locale.ROOT)},
                        new String[]{"DNI", ValidadorDni.enmascarar(u.getDni())},
                        new String[]{"Domicilio declarado", (c.getDistrito() == null ? "-" : c.getDistrito() + ", " + c.getProvincia()
                                + ", " + c.getDepartamento()) + " - Perú"},
                        new String[]{"Solicitud", codigoSolicitud},
                        new String[]{"Ingreso declarado", "S/ " + s.getIngresoDeclarado()},
                        new String[]{"Neto según boleta", boleta.getMontoDocumento() == null ? "-" : "S/ " + boleta.getMontoDocumento()},
                        new String[]{"Periodo de pago", boleta.getPeriodo() == null ? "-" : boleta.getPeriodo()},
                        new String[]{"Empleador", boleta.getEmpleador() == null ? "-" : boleta.getEmpleador()},
                        new String[]{"Validada por", boleta.getVerificador() == null ? "-" : boleta.getVerificador().getNombreCompleto()},
                        new String[]{"Fecha de validación", boleta.getFechaVerificacion() == null ? "-" : FECHA.format(boleta.getFechaVerificacion())},
                        new String[]{"Huella del archivo (SHA-256)", boleta.getHashSha256().substring(0, 32) + "..."},
                        new String[]{"Emitida el", FECHA.format(LocalDateTime.now())}),
                "Constancia generada a partir de la boleta de pago validada. No reemplaza a la boleta original.");

        auditoria.registrar("CONSTANCIA_INGRESOS_EMITIDA", "SolicitudPrestamo", s.getId(), codigoSolicitud + " · " + codigoConstancia);
        return new Constancia(pdf, "constancia-ingresos-" + codigoSolicitud + ".pdf");
    }

    private static String huella(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
