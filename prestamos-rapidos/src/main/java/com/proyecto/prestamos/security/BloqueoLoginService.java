package com.proyecto.prestamos.security;

import com.proyecto.prestamos.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de intentos de inicio de sesión.
 * <p>
 * Tras {@code max-intentos} contraseñas incorrectas seguidas, la cuenta se bloquea {@code minutos-bloqueo}
 * minutos (aunque luego se escriba la contraseña correcta). Un acceso correcto o un restablecimiento de
 * contraseña reinicia el contador. El contador vive en memoria (se reinicia al apagar el servidor) y
 * se aplica igual a cuentas existentes e inexistentes, para no revelar qué correos o DNI están registrados.
 */
@Service
public class BloqueoLoginService {

    /** Resultado de registrar un fallo. */
    public record Fallo(int intentosRestantes, boolean bloqueado, long segundosBloqueo) {
    }

    private static final class Registro {
        int fallos;
        Instant bloqueadoHasta;
        Instant ultimoFallo = Instant.now();
    }

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final int maxIntentos;
    private final Duration duracionBloqueo;

    public BloqueoLoginService(@Value("${app.seguridad.login.max-intentos:5}") int maxIntentos,
                               @Value("${app.seguridad.login.minutos-bloqueo:15}") int minutosBloqueo) {
        this.maxIntentos = Math.max(1, maxIntentos);
        this.duracionBloqueo = Duration.ofMinutes(Math.max(1, minutosBloqueo));
    }

    public int getMaxIntentos() {
        return maxIntentos;
    }

    private static String clave(String identificador) {
        return identificador == null ? "" : identificador.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /** Lanza 423 si la cuenta está bloqueada ahora mismo. */
    public void exigirNoBloqueado(String identificador) {
        Registro r = registros.get(clave(identificador));
        if (r == null || r.bloqueadoHasta == null) {
            return;
        }
        long restantes = Duration.between(Instant.now(), r.bloqueadoHasta).getSeconds();
        if (restantes <= 0) {
            registros.remove(clave(identificador));      // el bloqueo terminó: empieza de cero
            return;
        }
        throw new ApiException(HttpStatus.LOCKED, "CUENTA_BLOQUEADA", mensajeBloqueo(restantes));
    }

    /** Cuenta un fallo y dice cuántos intentos quedan (o que quedó bloqueada). */
    public Fallo registrarFallo(String identificador) {
        limpiarViejos();
        Registro r = registros.computeIfAbsent(clave(identificador), k -> new Registro());
        synchronized (r) {
            r.fallos++;
            r.ultimoFallo = Instant.now();
            if (r.fallos >= maxIntentos) {
                r.bloqueadoHasta = Instant.now().plus(duracionBloqueo);
                return new Fallo(0, true, duracionBloqueo.getSeconds());
            }
            return new Fallo(maxIntentos - r.fallos, false, 0);
        }
    }

    public void reiniciar(String identificador) {
        registros.remove(clave(identificador));
    }

    public static String mensajeBloqueo(long segundos) {
        long min = Math.max(1, (segundos + 59) / 60);
        return "Cuenta bloqueada temporalmente por demasiados intentos fallidos. Vuelve a intentarlo en "
                + min + (min == 1 ? " minuto" : " minutos") + " o restablece tu contraseña.";
    }

    /** Evita que el mapa crezca sin límite con identificadores inventados. */
    private void limpiarViejos() {
        if (registros.size() < 5000) {
            return;
        }
        Instant corte = Instant.now().minus(duracionBloqueo);
        registros.entrySet().removeIf(e -> e.getValue().ultimoFallo.isBefore(corte)
                && (e.getValue().bloqueadoHasta == null || e.getValue().bloqueadoHasta.isBefore(Instant.now())));
    }
}
