package com.proyecto.prestamos.security.dosfactores;

import com.proyecto.prestamos.entity.CodigoDosFactores;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.exception.ApiException;
import com.proyecto.prestamos.repository.CodigoDosFactoresRepository;
import com.proyecto.prestamos.service.AuditoriaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * Verificación en dos pasos por correo electrónico.
 * Reglas: código de un solo uso, válido N minutos, máximo de intentos, espera para reenviar y
 * límite de envíos por ventana de tiempo. Solo se guarda el HMAC-SHA256 del código.
 */
@Service
public class DosFactoresService {

    /** Resultado de enviar un código (para la interfaz). */
    public record Envio(String correoEnmascarado, long expiraEnSegundos, long reenviarEnSegundos) {
    }

    private final CodigoDosFactoresRepository repositorio;
    private final EnvioCorreoService correo;
    private final AuditoriaService auditoria;
    private final byte[] secreto;
    private final boolean habilitado;
    private final int minutosValidez;
    private final int maxIntentos;
    private final int segundosReenvio;
    private final int maxEnviosVentana;
    private final int minutosVentana;

    public DosFactoresService(CodigoDosFactoresRepository repositorio, EnvioCorreoService correo,
                              AuditoriaService auditoria,
                              @Value("${app.seguridad.dos-factores.secreto}") String secreto,
                              @Value("${app.seguridad.dos-factores.habilitado}") boolean habilitado,
                              @Value("${app.seguridad.dos-factores.minutos-validez}") int minutosValidez,
                              @Value("${app.seguridad.dos-factores.max-intentos}") int maxIntentos,
                              @Value("${app.seguridad.dos-factores.segundos-reenvio}") int segundosReenvio,
                              @Value("${app.seguridad.dos-factores.max-envios}") int maxEnviosVentana,
                              @Value("${app.seguridad.dos-factores.minutos-ventana}") int minutosVentana) {
        this.repositorio = repositorio;
        this.correo = correo;
        this.auditoria = auditoria;
        this.secreto = secreto.getBytes(StandardCharsets.UTF_8);
        this.habilitado = habilitado;
        this.minutosValidez = minutosValidez;
        this.maxIntentos = maxIntentos;
        this.segundosReenvio = segundosReenvio;
        this.maxEnviosVentana = maxEnviosVentana;
        this.minutosVentana = minutosVentana;
    }

    public boolean estaHabilitado() {
        return habilitado;
    }

    /**
     * Genera un código nuevo (invalida los anteriores) y lo envía por correo.
     * Si el correo falla, la transacción se revierte y no queda un código huérfano.
     */
    @Transactional
    public Envio enviarCodigo(Usuario u, String ip) {
        LocalDateTime ahora = LocalDateTime.now();
        repositorio.findFirstByUsuarioIdOrderByFechaCreacionDesc(u.getId()).ifPresent(ultimo -> {
            long transcurridos = Duration.between(ultimo.getFechaCreacion(), ahora).getSeconds();
            if (transcurridos < segundosReenvio) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "REENVIO_MUY_PRONTO",
                        "Espere " + (segundosReenvio - transcurridos) + " segundos para pedir otro código");
            }
        });
        if (repositorio.countByUsuarioIdAndFechaCreacionAfter(u.getId(), ahora.minusMinutes(minutosVentana)) >= maxEnviosVentana) {
            auditoria.registrar(u.getEmail(), "2FA_LIMITE_ENVIOS", "Usuario", u.getId(), "Límite de códigos alcanzado");
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "LIMITE_CODIGOS",
                    "Se enviaron demasiados códigos. Intente nuevamente en " + minutosVentana + " minutos");
        }

        repositorio.invalidarVigentes(u.getId());
        String codigo = GeneradorCodigo.generar();
        CodigoDosFactores c = new CodigoDosFactores();
        c.setUsuario(u);
        c.setCodigoHash(hmac(u.getId(), codigo));
        c.setExpiraEn(ahora.plusMinutes(minutosValidez));
        c.setIpSolicitud(ip == null || ip.length() <= 45 ? ip : ip.substring(0, 45));
        repositorio.save(c);

        correo.enviarCodigo(u.getEmail(), u.getNombres(), codigo, minutosValidez);
        auditoria.registrar(u.getEmail(), "2FA_CODIGO_ENVIADO", "Usuario", u.getId(),
                "Código enviado a " + EnvioCorreoService.enmascarar(correo.destinoReal(u.getEmail())));
        return new Envio(EnvioCorreoService.enmascarar(correo.destinoReal(u.getEmail())),
                minutosValidez * 60L, segundosReenvio);
    }

    /**
     * Verifica el código. Lanza ApiException con:
     * CODIGO_INCORRECTO (quedan intentos), CODIGO_BLOQUEADO (se agotaron), CODIGO_EXPIRADO, SIN_CODIGO.
     * noRollbackFor: el intento fallido debe quedar guardado aunque se lance la excepción.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public void verificar(Usuario u, String ingresado) {
        CodigoDosFactores c = repositorio.findFirstByUsuarioIdAndUsadoFalseAndInvalidadoFalseOrderByFechaCreacionDesc(u.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "SIN_CODIGO",
                        "No hay un código vigente. Inicie sesión nuevamente"));
        if (LocalDateTime.now().isAfter(c.getExpiraEn())) {
            c.setInvalidado(true);
            auditoria.registrar(u.getEmail(), "2FA_EXPIRADO", "Usuario", u.getId(), "Código vencido");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "CODIGO_EXPIRADO", "El código venció. Solicite uno nuevo");
        }

        String codigo = GeneradorCodigo.normalizar(ingresado);
        boolean correcto = GeneradorCodigo.esFormatoValido(codigo)
                && MessageDigest.isEqual(hmac(u.getId(), codigo).getBytes(StandardCharsets.US_ASCII),
                c.getCodigoHash().getBytes(StandardCharsets.US_ASCII));
        if (!correcto) {
            c.setIntentos(c.getIntentos() + 1);
            int restantes = maxIntentos - c.getIntentos();
            if (restantes <= 0) {
                c.setInvalidado(true);
                auditoria.registrar(u.getEmail(), "2FA_BLOQUEADO", "Usuario", u.getId(), "Se agotaron los intentos");
                throw new ApiException(HttpStatus.UNAUTHORIZED, "CODIGO_BLOQUEADO",
                        "Se agotaron los intentos. Inicie sesión nuevamente para recibir otro código");
            }
            auditoria.registrar(u.getEmail(), "2FA_FALLIDO", "Usuario", u.getId(), "Código incorrecto");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "CODIGO_INCORRECTO",
                    "Código incorrecto. Le quedan " + restantes + (restantes == 1 ? " intento" : " intentos"));
        }
        c.setUsado(true);
        c.setFechaUso(LocalDateTime.now());
        auditoria.registrar(u.getEmail(), "2FA_VERIFICADO", "Usuario", u.getId(), "Verificación en dos pasos correcta");
    }

    /** HMAC-SHA256(secreto, idUsuario:codigo). El id evita que un mismo código tenga el mismo hash en dos cuentas. */
    String hmac(Long usuarioId, String codigo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((usuarioId + ":" + codigo).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo calcular el HMAC del código", e);
        }
    }
}
