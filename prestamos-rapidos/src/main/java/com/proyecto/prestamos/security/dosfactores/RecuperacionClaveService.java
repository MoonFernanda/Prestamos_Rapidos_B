package com.proyecto.prestamos.security.dosfactores;

import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.exception.ApiException;
import com.proyecto.prestamos.repository.UsuarioRepository;
import com.proyecto.prestamos.security.BloqueoLoginService;
import com.proyecto.prestamos.service.AuditoriaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Olvidé mi contraseña": envía un código de un solo uso al correo de la cuenta y, con ese código,
 * permite definir una contraseña nueva.
 * <p>
 * Seguridad: la respuesta de la solicitud es SIEMPRE la misma exista o no la cuenta (no revela qué
 * correos o DNI están registrados); el código vence, tiene máximo de intentos y se guarda como HMAC;
 * al cambiar la contraseña se levanta el bloqueo por intentos fallidos. Las solicitudes pendientes
 * viven en memoria del servidor.
 */
@Service
public class RecuperacionClaveService {

    /** Respuesta uniforme de la solicitud. */
    public record Solicitud(String mensaje, long codigoExpiraEnSegundos, long reenviarEnSegundos) {
    }

    private static final class Pendiente {
        Long usuarioId;
        String codigoHash;
        Instant expira;
        Instant ultimoEnvio;
        int envios;
        int intentos;
    }

    private static final String MENSAJE = "Si la cuenta existe, enviamos un código de recuperación a su correo registrado.";

    private final Map<String, Pendiente> pendientes = new ConcurrentHashMap<>();
    private final UsuarioRepository usuarios;
    private final EnvioCorreoService correo;
    private final PasswordEncoder encoder;
    private final AuditoriaService auditoria;
    private final BloqueoLoginService bloqueo;
    private final byte[] secreto;
    private final int minutosValidez;
    private final int maxIntentos;
    private final int segundosReenvio;
    private final int maxEnvios;

    public RecuperacionClaveService(UsuarioRepository usuarios, EnvioCorreoService correo, PasswordEncoder encoder,
                                    AuditoriaService auditoria, BloqueoLoginService bloqueo,
                                    @Value("${app.seguridad.dos-factores.secreto}") String secreto,
                                    @Value("${app.seguridad.recuperacion.minutos-validez:10}") int minutosValidez,
                                    @Value("${app.seguridad.recuperacion.max-intentos:5}") int maxIntentos,
                                    @Value("${app.seguridad.recuperacion.segundos-reenvio:60}") int segundosReenvio,
                                    @Value("${app.seguridad.recuperacion.max-envios:5}") int maxEnvios) {
        this.usuarios = usuarios;
        this.correo = correo;
        this.encoder = encoder;
        this.auditoria = auditoria;
        this.bloqueo = bloqueo;
        this.secreto = secreto.getBytes(StandardCharsets.UTF_8);
        this.minutosValidez = minutosValidez;
        this.maxIntentos = maxIntentos;
        this.segundosReenvio = segundosReenvio;
        this.maxEnvios = maxEnvios;
    }

    private static String clave(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private Usuario buscar(String login) {
        String l = login.trim();
        return usuarios.findByEmailIgnoreCase(l).or(() -> usuarios.findByDni(l)).orElse(null);
    }

    /** Paso 1: genera y envía el código. Responde igual exista o no la cuenta. */
    public Solicitud solicitar(String login, String ip) {
        Solicitud respuesta = new Solicitud(MENSAJE, minutosValidez * 60L, segundosReenvio);
        Usuario u = buscar(login);
        if (u == null || !u.isActivo()) {
            return respuesta;
        }
        Pendiente previo = pendientes.get(clave(login));
        Instant ahora = Instant.now();
        if (previo != null && previo.ultimoEnvio != null
                && Duration.between(previo.ultimoEnvio, ahora).getSeconds() < segundosReenvio) {
            return respuesta;                               // reenvío muy pronto: se ignora en silencio
        }
        if (previo != null && previo.envios >= maxEnvios && previo.expira.isAfter(ahora)) {
            return respuesta;                               // demasiados envíos: se ignora en silencio
        }
        String codigo = GeneradorCodigo.generar();
        Pendiente p = new Pendiente();
        p.usuarioId = u.getId();
        p.codigoHash = hash(codigo);
        p.expira = ahora.plus(Duration.ofMinutes(minutosValidez));
        p.ultimoEnvio = ahora;
        p.envios = previo == null ? 1 : previo.envios + 1;
        correo.enviarCodigo(u.getEmail(), u.getNombres(), codigo, minutosValidez, "restablecer tu contraseña");
        pendientes.put(clave(login), p);
        auditoria.registrar(u.getEmail(), "CLAVE_RECUPERACION_SOLICITADA", "Usuario", u.getId(),
                "Código de recuperación enviado");
        return respuesta;
    }

    /** Paso 2: valida el código y guarda la contraseña nueva. */
    @Transactional
    public void restablecer(String login, String codigo, String nuevaPassword) {
        Pendiente p = pendientes.get(clave(login));
        if (p == null || p.expira.isBefore(Instant.now())) {
            pendientes.remove(clave(login));
            throw new ApiException(HttpStatus.BAD_REQUEST, "CODIGO_INVALIDO",
                    "El código es incorrecto o ya venció. Solicita uno nuevo.");
        }
        if (!GeneradorCodigo.esFormatoValido(codigo) || !iguales(hash(GeneradorCodigo.normalizar(codigo)), p.codigoHash)) {
            p.intentos++;
            if (p.intentos >= maxIntentos) {
                pendientes.remove(clave(login));
                throw new ApiException(HttpStatus.BAD_REQUEST, "CODIGO_BLOQUEADO",
                        "Superaste los intentos permitidos. Solicita un código nuevo.");
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "CODIGO_INVALIDO",
                    "Código incorrecto. Te quedan " + (maxIntentos - p.intentos) + " intentos.");
        }
        Usuario u = usuarios.findById(p.usuarioId).orElseThrow();
        if (encoder.matches(nuevaPassword, u.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CLAVE_IGUAL",
                    "La contraseña nueva debe ser distinta de la actual.");
        }
        u.setPasswordHash(encoder.encode(nuevaPassword));
        usuarios.save(u);
        pendientes.remove(clave(login));
        bloqueo.reiniciar(login);
        bloqueo.reiniciar(u.getEmail());
        bloqueo.reiniciar(u.getDni());
        auditoria.registrar(u.getEmail(), "CLAVE_RESTABLECIDA", "Usuario", u.getId(),
                "Contraseña restablecida con código enviado al correo");
    }

    private String hash(String codigo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo calcular el HMAC del código", e);
        }
    }

    private static boolean iguales(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
