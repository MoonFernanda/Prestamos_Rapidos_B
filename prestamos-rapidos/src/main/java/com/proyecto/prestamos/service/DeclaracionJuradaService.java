package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.util.Codigos;
import com.proyecto.prestamos.util.DeclaracionJurada;
import com.proyecto.prestamos.util.PdfDemo;
import com.proyecto.prestamos.util.verificacion.ValidadorDni;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Declaración jurada del cliente: se acepta al enviar la solicitud (queda con fecha, IP y versión
 * del texto) y se puede descargar en PDF como constancia.
 */
@Service
@RequiredArgsConstructor
public class DeclaracionJuradaService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SolicitudService solicitudService;
    private final AuditoriaService auditoria;

    /** PDF listo para descargar y su nombre de archivo. */
    public record Pdf(byte[] contenido, String nombreArchivo) {
    }

    @Transactional(readOnly = true)
    public Pdf generar(Long solicitudId) {
        SolicitudPrestamo s = solicitudService.obtener(solicitudId);
        solicitudService.verificarAcceso(s);
        if (!Boolean.TRUE.equals(s.getDeclaracionJurada())) {
            throw new ConflictoException("SIN_DECLARACION_JURADA",
                    "Esta solicitud se registró antes de exigir la declaración jurada");
        }
        Usuario u = s.getCliente().getUsuario();
        String codigoSolicitud = Codigos.solicitud(s.getId(), s.getFechaSolicitud());
        String codigo = "DJ-" + huella(s.getId() + "|" + u.getDni() + "|" + s.getDeclaracionJuradaFecha())
                .substring(0, 10).toUpperCase(Locale.ROOT);

        byte[] pdf = PdfDemo.generarConParrafos("DECLARACIÓN JURADA DEL SOLICITANTE",
                "Crédito Ágil · Plataforma académica de préstamos (Perú)",
                "ACEPTADA ELECTRÓNICAMENTE · VERSIÓN " + s.getDeclaracionJuradaVersion() + " · CÓDIGO " + codigo,
                List.of(
                        new String[]{"Declarante", u.getNombreCompleto().toUpperCase(Locale.ROOT)},
                        new String[]{"DNI", ValidadorDni.enmascarar(u.getDni())},
                        new String[]{"Solicitud", codigoSolicitud + " · S/ " + s.getMonto() + " a " + s.getPlazoMeses() + " meses"},
                        new String[]{"Ingreso mensual declarado", "S/ " + s.getIngresoDeclarado()},
                        new String[]{"Tipo de ingreso", s.getTipoIngresoEfectivo().getDescripcion()
                                + " · reconocido S/ " + s.getIngresoParaPolitica()
                                + (s.getValorAval().signum() > 0 ? " · aval de productos S/ " + s.getValorAval() : "")},
                        new String[]{"Aceptada el", FECHA.format(s.getDeclaracionJuradaFecha())
                                + (s.getDeclaracionJuradaIp() == null ? "" : " · IP " + s.getDeclaracionJuradaIp())}),
                DeclaracionJurada.ENCABEZADO, DeclaracionJurada.CLAUSULAS,
                "La aceptación se registró con la sesión autenticada del cliente (contraseña y código de verificación).");

        auditoria.registrar("DECLARACION_JURADA_DESCARGADA", "SolicitudPrestamo", s.getId(), codigoSolicitud + " · " + codigo);
        return new Pdf(pdf, "declaracion-jurada-" + codigoSolicitud + ".pdf");
    }

    private static String huella(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
