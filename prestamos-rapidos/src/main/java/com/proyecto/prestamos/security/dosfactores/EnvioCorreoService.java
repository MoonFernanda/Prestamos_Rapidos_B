package com.proyecto.prestamos.security.dosfactores;

import com.proyecto.prestamos.exception.ApiException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.util.Arrays;

/**
 * Envía el código de verificación por correo (SMTP). El HTML del mensaje se arma aquí mismo
 * (sin motor de plantillas) y el nombre del usuario se escapa para evitar inyección de HTML.
 * <p>
 * Si no hay SMTP configurado (MAIL_USERNAME vacío) y el modo consola está activo, el código se
 * muestra en la consola de IntelliJ: SOLO para desarrollo; se bloquea con el perfil "prod".
 */
@Slf4j
@Service
public class EnvioCorreoService {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String usuarioSmtp;
    private final String remitente;
    private final String redirigirDemoA;
    private final boolean modoConsola;
    private final boolean perfilProduccion;

    public EnvioCorreoService(ObjectProvider<JavaMailSender> mailSender,
                              Environment entorno,
                              @Value("${spring.mail.username:}") String usuarioSmtp,
                              @Value("${app.correo.remitente:}") String remitente,
                              @Value("${app.correo.redirigir-demo-a:}") String redirigirDemoA,
                              @Value("${app.seguridad.dos-factores.modo-consola}") boolean modoConsola) {
        this.mailSender = mailSender;
        this.usuarioSmtp = usuarioSmtp;
        this.remitente = remitente.isBlank() ? usuarioSmtp : remitente;
        this.redirigirDemoA = redirigirDemoA;
        this.modoConsola = modoConsola;
        this.perfilProduccion = Arrays.asList(entorno.getActiveProfiles()).contains("prod");
        if (!smtpConfigurado()) {
            log.warn("SMTP no configurado (MAIL_USERNAME vacío): {}", modoConsola && !perfilProduccion
                    ? "los códigos 2FA se mostrarán en la CONSOLA (solo desarrollo)"
                    : "no se podrán enviar códigos 2FA");
        }
    }

    /** Correo al que realmente se enviará (las cuentas @demo.com pueden redirigirse a un buzón real). */
    public String destinoReal(String correoUsuario) {
        if (!redirigirDemoA.isBlank() && correoUsuario.toLowerCase().endsWith("@demo.com")) {
            return redirigirDemoA;
        }
        return correoUsuario;
    }

    public void enviarCodigo(String correoUsuario, String nombre, String codigo, int minutosValidez) {
        enviarCodigo(correoUsuario, nombre, codigo, minutosValidez, "completar tu inicio de sesión");
    }

    /** @param proposito para qué sirve el código, p. ej. "confirmar tu correo y crear tu cuenta" */
    public void enviarCodigo(String correoUsuario, String nombre, String codigo, int minutosValidez, String proposito) {
        String destino = destinoReal(correoUsuario);
        if (!smtpConfigurado()) {
            if (modoConsola && !perfilProduccion) {
                log.warn("""

                        ================= 2FA · MODO DESARROLLO (sin SMTP) =================
                          Código para {} : {}   (válido {} minutos)
                          Configure MAIL_USERNAME y MAIL_PASSWORD para enviarlo por correo.
                        ====================================================================""",
                        destino, codigo, minutosValidez);
                return;
            }
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CORREO_NO_CONFIGURADO",
                    "El envío de correos no está configurado; contacte al administrador");
        }
        try {
            String html = htmlDelCodigo(nombre, codigo, minutosValidez, proposito);

            MimeMessage mensaje = mailSender.getObject().createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(mensaje, true, "UTF-8");
            h.setFrom(remitente, "Crédito Ágil");
            h.setTo(destino);
            h.setSubject("Tu código de verificación: " + codigo);
            h.setText("Hola " + nombre + ", tu código para " + proposito + " es " + codigo
                    + ". Vence en " + minutosValidez + " minutos. Si no fuiste tú, ignora este correo.", html);
            mailSender.getObject().send(mensaje);
            log.info("Código 2FA enviado a {}", enmascarar(destino));
        } catch (Exception e) {
            log.error("No se pudo enviar el correo 2FA: {}", e.getClass().getSimpleName());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CORREO_NO_ENVIADO",
                    "No se pudo enviar el código a su correo. Intente nuevamente en unos minutos");
        }
    }

    /** HTML del correo (estilos en línea: es lo que soportan los clientes de correo). */
    static String htmlDelCodigo(String nombre, String codigo, int minutos, String proposito) {
        return """
                <!DOCTYPE html>
                <html lang="es"><body style="margin:0;padding:0;background:#f1f5f9;font-family:Arial,Helvetica,sans-serif;color:#0f172a">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f1f5f9;padding:24px 0"><tr><td align="center">
                <table role="presentation" width="480" cellpadding="0" cellspacing="0" style="max-width:480px;width:100%%;background:#ffffff;border-radius:14px;overflow:hidden">
                  <tr><td style="background:#0c2135;color:#ffffff;padding:18px 24px;font-size:17px;font-weight:bold">Crédito Ágil</td></tr>
                  <tr><td style="padding:26px 24px 8px">
                    <p style="margin:0 0 12px;font-size:15px">Hola <strong>%s</strong>,</p>
                    <p style="margin:0 0 18px;font-size:14px;color:#475569">Usa este código para %s:</p>
                    <div style="text-align:center;margin:0 0 18px">
                      <span style="display:inline-block;font-size:34px;font-weight:bold;letter-spacing:10px;color:#0c2135;background:#e6f4f3;border-radius:10px;padding:14px 18px 14px 28px;font-family:'Courier New',monospace">%s</span>
                    </div>
                    <p style="margin:0 0 6px;font-size:13px;color:#475569">Vence en <strong>%d minutos</strong> y solo puede usarse una vez.</p>
                    <p style="margin:0 0 18px;font-size:13px;color:#475569">Si no fuiste tú, ignora este correo.</p>
                  </td></tr>
                  <tr><td style="padding:14px 24px 22px;font-size:11px;color:#94a3b8;border-top:1px solid #e2e8f0">
                    Nunca compartas este código. Crédito Ágil no te lo pedirá por teléfono ni por mensaje.<br>
                    Proyecto académico · Universidad Tecnológica del Perú.
                  </td></tr>
                </table></td></tr></table></body></html>
                """.formatted(escaparHtml(nombre), escaparHtml(proposito), escaparHtml(codigo), minutos);
    }

    static String escaparHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private boolean smtpConfigurado() {
        return !usuarioSmtp.isBlank() && mailSender.getIfAvailable() != null;
    }

    /** "juan.perez@gmail.com" -> "ju*******@gmail.com" */
    public static String enmascarar(String correo) {
        if (correo == null || !correo.contains("@")) {
            return "***";
        }
        int arroba = correo.indexOf('@');
        String usuario = correo.substring(0, arroba);
        String visible = usuario.length() <= 2 ? usuario.substring(0, 1) : usuario.substring(0, 2);
        return visible + "*".repeat(Math.max(3, usuario.length() - visible.length())) + correo.substring(arroba);
    }
}
