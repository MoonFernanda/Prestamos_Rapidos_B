package com.proyecto.prestamos.security.dosfactores;

import com.proyecto.prestamos.dto.RegistroClienteRequest;
import com.proyecto.prestamos.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registros de clientes PENDIENTES de verificar el correo.
 * <p>
 * Regla: una cuenta no se guarda en la base de datos hasta que el correo se confirme con el código
 * enviado. Por eso los datos del registro viven solo en la MEMORIA del servidor, con vencimiento,
 * con la contraseña ya cifrada (BCrypt) y el código guardado como HMAC. Si el servidor se reinicia
 * o el tiempo vence, el registro pendiente desaparece y la persona debe empezar de nuevo.
 */
@Service
public class RegistroPendienteService {

    /** Lo que ve el frontend al iniciar (o reenviar) la verificación del correo. */
    public record Inicio(String registroId, String correoDestino, long codigoExpiraEnSegundos, long reenviarEnSegundos) {
    }

    /** Datos listos para crear la cuenta: el registro (sin contraseña en claro) y su hash BCrypt. */
    public record Datos(RegistroClienteRequest registro, String passwordHash) {
    }

    private static final class Pendiente {
        Datos datos;
        String codigoHash;
        Instant codigoExpira;
        Instant registroExpira;
        Instant ultimoEnvio;
        int envios;
        int intentos;
    }

    private final Map<String, Pendiente> pendientes = new ConcurrentHashMap<>();
    private final EnvioCorreoService correo;
    private final byte[] secreto;
    private final int minutosValidez;
    private final int maxIntentos;
    private final int segundosReenvio;
    private final int maxEnvios;
    private final int minutosRegistro;
    private final int maxPendientes;

    public RegistroPendienteService(EnvioCorreoService correo,
                                    @Value("${app.seguridad.dos-factores.secreto}") String secreto,
                                    @Value("${app.seguridad.dos-factores.minutos-validez}") int minutosValidez,
                                    @Value("${app.seguridad.dos-factores.max-intentos}") int maxIntentos,
                                    @Value("${app.seguridad.dos-factores.segundos-reenvio}") int segundosReenvio,
                                    @Value("${app.seguridad.dos-factores.max-envios}") int maxEnvios,
                                    @Value("${app.registro.minutos-pendiente}") int minutosRegistro,
                                    @Value("${app.registro.max-pendientes}") int maxPendientes) {
        this.correo = correo;
        this.secreto = secreto.getBytes(StandardCharsets.UTF_8);
        this.minutosValidez = minutosValidez;
        this.maxIntentos = maxIntentos;
        this.segundosReenvio = segundosReenvio;
        this.maxEnvios = maxEnvios;
        this.minutosRegistro = minutosRegistro;
        this.maxPendientes = maxPendientes;
    }

    /** Paso 1: guarda el registro en memoria y envía el código al correo. No toca la base de datos. */
    public synchronized Inicio iniciar(RegistroClienteRequest registroSinClave, String passwordHash) {
        Instant ahora = Instant.now();
        pendientes.values().removeIf(p -> ahora.isAfter(p.registroExpira));
        // Un nuevo intento con el mismo correo o DNI reemplaza al anterior
        String email = registroSinClave.email().trim().toLowerCase();
        pendientes.values().removeIf(p -> p.datos.registro().email().trim().equalsIgnoreCase(email)
                || p.datos.registro().dni().equals(registroSinClave.dni()));
        if (pendientes.size() >= maxPendientes) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "REGISTRO_SATURADO",
                    "Hay demasiados registros en curso. Intente nuevamente en unos minutos");
        }
        Pendiente p = new Pendiente();
        p.datos = new Datos(registroSinClave, passwordHash);
        p.registroExpira = ahora.plus(Duration.ofMinutes(minutosRegistro));
        String id = UUID.randomUUID().toString();
        enviarCodigo(id, p, ahora);
        pendientes.put(id, p);
        return inicio(id, p);
    }

    public synchronized Inicio reenviar(String registroId) {
        Pendiente p = obtener(registroId);
        Instant ahora = Instant.now();
        long transcurridos = Duration.between(p.ultimoEnvio, ahora).getSeconds();
        if (transcurridos < segundosReenvio) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "REENVIO_MUY_PRONTO",
                    "Espere " + (segundosReenvio - transcurridos) + " segundos para pedir otro código");
        }
        if (p.envios >= maxEnvios) {
            pendientes.remove(registroId);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "LIMITE_CODIGOS",
                    "Se enviaron demasiados códigos. Complete el registro nuevamente");
        }
        enviarCodigo(registroId, p, ahora);
        return inicio(registroId, p);
    }

    /**
     * Paso 2: valida el código. Si es correcto devuelve los datos para crear la cuenta y elimina el
     * pendiente (un solo uso). Códigos de error: CODIGO_INCORRECTO, CODIGO_EXPIRADO, REGISTRO_BLOQUEADO,
     * REGISTRO_EXPIRADO.
     */
    public synchronized Datos verificar(String registroId, String codigoIngresado) {
        Pendiente p = obtener(registroId);
        if (Instant.now().isAfter(p.codigoExpira)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "CODIGO_EXPIRADO", "El código venció. Solicite uno nuevo");
        }
        String codigo = GeneradorCodigo.normalizar(codigoIngresado);
        boolean correcto = GeneradorCodigo.esFormatoValido(codigo)
                && MessageDigest.isEqual(hmac(registroId, codigo).getBytes(StandardCharsets.US_ASCII),
                p.codigoHash.getBytes(StandardCharsets.US_ASCII));
        if (!correcto) {
            p.intentos++;
            int restantes = maxIntentos - p.intentos;
            if (restantes <= 0) {
                pendientes.remove(registroId);
                throw new ApiException(HttpStatus.UNAUTHORIZED, "REGISTRO_BLOQUEADO",
                        "Se agotaron los intentos. Complete el registro nuevamente");
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, "CODIGO_INCORRECTO",
                    "Código incorrecto. Le quedan " + restantes + (restantes == 1 ? " intento" : " intentos"));
        }
        pendientes.remove(registroId);
        return p.datos;
    }

    /** Cantidad de registros esperando verificación (para pruebas y monitoreo). */
    public int enCurso() {
        return pendientes.size();
    }

    private Pendiente obtener(String registroId) {
        Pendiente p = registroId == null ? null : pendientes.get(registroId);
        if (p == null || Instant.now().isAfter(p.registroExpira)) {
            pendientes.remove(registroId == null ? "" : registroId);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REGISTRO_EXPIRADO",
                    "El registro pendiente no existe o venció. Complete el formulario nuevamente");
        }
        return p;
    }

    private void enviarCodigo(String id, Pendiente p, Instant ahora) {
        String codigo = GeneradorCodigo.generar();
        // Primero se envía: si el correo falla, no queda un código que nadie recibió
        correo.enviarCodigo(p.datos.registro().email(), p.datos.registro().nombres(), codigo, minutosValidez,
                "confirmar tu correo y crear tu cuenta");
        p.codigoHash = hmac(id, codigo);
        p.codigoExpira = ahora.plus(Duration.ofMinutes(minutosValidez));
        p.ultimoEnvio = ahora;
        p.envios++;
        p.intentos = 0;
    }

    private Inicio inicio(String id, Pendiente p) {
        return new Inicio(id, EnvioCorreoService.enmascarar(correo.destinoReal(p.datos.registro().email())),
                minutosValidez * 60L, segundosReenvio);
    }

    String hmac(String registroId, String codigo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((registroId + ":" + codigo).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo calcular el HMAC del código", e);
        }
    }
}
