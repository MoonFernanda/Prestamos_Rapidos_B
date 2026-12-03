package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.DniAutocompletadoDto;
import com.proyecto.prestamos.exception.ApiException;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.repository.UsuarioRepository;
import com.proyecto.prestamos.service.identidad.ProveedorIdentidad;
import com.proyecto.prestamos.service.identidad.ResultadoConsultaIdentidad;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Autocompleta nombres y apellidos al escribir el DNI en el registro (consulta pública, sin sesión).
 * <p>
 * Es un endpoint sin login, así que se protege: formato de DNI, DNI ya registrado (no gasta cupo), límite por IP,
 * caché en memoria (el mismo DNI no se vuelve a consultar) y reserva del cupo del plan. Devuelve SOLO nombres.
 * Los nombres no se guardan: el registro los vuelve a comparar con el proveedor en la verificación de identidad.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConsultaDniRegistroService {

    private static final Duration VIGENCIA_CACHE = Duration.ofMinutes(10);
    private static final int MAX_CACHE = 200;

    private final ProveedorIdentidad proveedor;
    private final VerificacionIdentidadService verificacionService;
    private final UsuarioRepository usuarioRepository;

    @Value("${app.identidad.autocompletar.habilitado:true}")
    private boolean habilitado;
    @Value("${app.identidad.autocompletar.max-por-ip-minuto:6}")
    private int maxPorIpMinuto;
    @Value("${app.identidad.cupo-reserva:0}")
    private int cupoReserva;

    private final AtomicInteger consumidasAqui = new AtomicInteger();
    private final Map<String, Deque<Long>> porIp = new LinkedHashMap<>();
    private final Map<String, Entrada> cache = new LinkedHashMap<>();

    private record Entrada(DniAutocompletadoDto datos, long expira) {
    }

    public DniAutocompletadoDto consultar(String dni, String ip) {
        if (dni == null || !dni.matches("\\d{8}")) {
            throw new DatosInvalidosException("DNI_INVALIDO", "El DNI debe tener 8 dígitos");
        }
        if (!habilitado || !proveedor.disponible()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AUTOCOMPLETADO_NO_DISPONIBLE",
                    "La consulta automática de DNI no está disponible. Escribe tus nombres manualmente.");
        }
        if (usuarioRepository.existsByDni(dni)) {
            throw new ConflictoException("DNI_DUPLICADO", "Ya existe una cuenta con ese DNI");
        }
        DniAutocompletadoDto enCache = leerCache(dni);
        if (enCache != null) {
            return enCache;
        }
        limitarPorIp(ip);
        if (verificacionService.consultasRestantes() - consumidasAqui.get() <= cupoReserva) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CUPO_RESERVADO",
                    "Se reservó el cupo de consultas. Escribe tus nombres manualmente.");
        }
        consumidasAqui.incrementAndGet();
        ResultadoConsultaIdentidad r = proveedor.consultar(dni);
        if (r.tipo() == ResultadoConsultaIdentidad.Tipo.ENCONTRADO) {
            String apellidos = (nvl(r.apellidoPaterno()) + " " + nvl(r.apellidoMaterno())).trim();
            DniAutocompletadoDto datos = new DniAutocompletadoDto(dni, nvl(r.nombres()).trim(), apellidos, proveedor.nombre());
            guardarCache(dni, datos);
            return datos;
        }
        if (r.tipo() == ResultadoConsultaIdentidad.Tipo.NO_ENCONTRADO) {
            throw new RecursoNoEncontradoException("DNI_NO_ENCONTRADO", "No se encontró ese DNI. Revisa el número o escribe tus nombres manualmente.");
        }
        log.warn("Autocompletado de DNI sin resultado: {}", r.codigo());
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AUTOCOMPLETADO_NO_DISPONIBLE",
                "No se pudo consultar el DNI ahora. Escribe tus nombres manualmente.");
    }

    /**
     * Uso interno del registro (paso 1): devuelve los nombres oficiales del proveedor para que el backend los use
     * en lugar de los que escribió el cliente. Nunca lanza excepciones: si el servicio no está disponible, el
     * DNI no se encuentra o se agotó el cupo reservado, devuelve vacío y el registro sigue con los datos enviados
     * (que luego se comparan en la verificación de identidad). Reutiliza la caché, así que el DNI que el
     * formulario ya autocompletó no vuelve a gastar cupo.
     */
    public java.util.Optional<DniAutocompletadoDto> nombresParaRegistro(String dni) {
        try {
            if (dni == null || !dni.matches("\\d{8}") || !habilitado || !proveedor.disponible()) {
                return java.util.Optional.empty();
            }
            DniAutocompletadoDto enCache = leerCache(dni);
            if (enCache != null) {
                return java.util.Optional.of(enCache);
            }
            limitarPorIp("registro-interno");
            if (verificacionService.consultasRestantes() - consumidasAqui.get() <= cupoReserva) {
                return java.util.Optional.empty();
            }
            consumidasAqui.incrementAndGet();
            ResultadoConsultaIdentidad r = proveedor.consultar(dni);
            if (r.tipo() != ResultadoConsultaIdentidad.Tipo.ENCONTRADO) {
                return java.util.Optional.empty();
            }
            DniAutocompletadoDto datos = new DniAutocompletadoDto(dni, nvl(r.nombres()).trim(),
                    (nvl(r.apellidoPaterno()) + " " + nvl(r.apellidoMaterno())).trim(), proveedor.nombre());
            guardarCache(dni, datos);
            return java.util.Optional.of(datos);
        } catch (RuntimeException e) {
            log.warn("No se pudo obtener los nombres oficiales para el registro: {}", e.getClass().getSimpleName());
            return java.util.Optional.empty();
        }
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    private synchronized DniAutocompletadoDto leerCache(String dni) {
        Entrada e = cache.get(dni);
        if (e == null || e.expira() < System.currentTimeMillis()) {
            cache.remove(dni);
            return null;
        }
        return e.datos();
    }

    private synchronized void guardarCache(String dni, DniAutocompletadoDto datos) {
        if (cache.size() >= MAX_CACHE) {
            cache.remove(cache.keySet().iterator().next());
        }
        cache.put(dni, new Entrada(datos, System.currentTimeMillis() + VIGENCIA_CACHE.toMillis()));
    }

    private synchronized void limitarPorIp(String ip) {
        long ahora = System.currentTimeMillis();
        if (porIp.size() > 5000) {
            porIp.clear();
        }
        Deque<Long> q = porIp.computeIfAbsent(ip == null ? "?" : ip, k -> new ArrayDeque<>());
        while (!q.isEmpty() && ahora - q.peekFirst() > 60_000) {
            q.pollFirst();
        }
        if (q.size() >= ("registro-interno".equals(ip) ? maxPorIpMinuto * 5 : maxPorIpMinuto)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "DEMASIADAS_CONSULTAS",
                    "Demasiadas consultas seguidas. Espera un minuto o escribe tus nombres manualmente.");
        }
        q.addLast(ahora);
    }
}
