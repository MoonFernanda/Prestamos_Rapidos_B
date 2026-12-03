package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.VerificacionManualRequest;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import org.springframework.beans.factory.annotation.Value;
import java.time.LocalDateTime;
import java.util.Optional;
import com.proyecto.prestamos.dto.VerificacionIdentidadDto;
import com.proyecto.prestamos.entity.VerificacionIdentidad;
import com.proyecto.prestamos.entity.enums.EstadoIdentidad;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.repository.ClienteRepository;
import com.proyecto.prestamos.repository.UsuarioRepository;
import com.proyecto.prestamos.repository.VerificacionIdentidadRepository;
import com.proyecto.prestamos.service.identidad.ProveedorIdentidad;
import com.proyecto.prestamos.service.identidad.ResultadoConsultaIdentidad;
import com.proyecto.prestamos.util.verificacion.ComparadorNombres;
import com.proyecto.prestamos.util.verificacion.ValidadorDni;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Verificación de identidad del cliente.
 * 1) valida el formato del DNI; 2) consulta al proveedor configurado; 3) compara los nombres
 * devueltos con los declarados; 4) guarda el resultado sin almacenar la respuesta del proveedor.
 * La identidad es independiente de los ingresos y del domicilio.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerificacionIdentidadService {

    private final ProveedorIdentidad proveedor;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final VerificacionIdentidadRepository verificacionRepository;
    private final AuditoriaService auditoria;

    /** Horas entre reintentos automáticos al iniciar sesión (0 = desactivado). */
    @Value("${app.identidad.reintento-login-horas}")
    private int horasReintentoLogin;

    /** Consultas que quedaban en el plan del proveedor al configurarlo (0 = sin límite). */
    @Value("${app.identidad.cupo-restante-inicial}")
    private int cupoRestanteInicial;
    /** TOTAL (el cupo dura toda la vida del plan) o MENSUAL (se reinicia cada mes calendario). */
    @Value("${app.identidad.cupo-periodo:TOTAL}")
    private String cupoPeriodo;

    /** Consultas que se reservan para registros y consultas del analista: las automáticas no las tocan. */
    @Value("${app.identidad.cupo-reserva}")
    private int cupoReserva;

    /** Resultados que no llegaron a consumir una consulta del plan. */
    static final java.util.List<String> CODIGOS_SIN_CONSUMO = java.util.List.of("PROVEEDOR_NO_CONFIGURADO", "NO_CONFIGURADO", "CREDENCIALES_INVALIDAS",
            "TIEMPO_ESPERA", "LIMITE_CONSULTAS", "DNI_FORMATO_INVALIDO");

    /** Un DNI que la fuente ya dijo no tener no se vuelve a consultar solo: lo resuelve un analista. */
    static final String SIN_DATOS_EN_FUENTE = "SIN_DATOS_EN_FUENTE";

    /** Resultado guardado cuando no había proveedor activo: no se consultó a nadie, así que se reintenta de inmediato. */
    static final String PROVEEDOR_NO_CONFIGURADO = "PROVEEDOR_NO_CONFIGURADO";

    /** Estado del proveedor para el panel del administrador. */
    public com.proyecto.prestamos.dto.EstadoProveedorIdentidadDto estadoProveedor() {
        boolean disponible = proveedor.disponible();
        int restantes = consultasRestantes();
        return new com.proyecto.prestamos.dto.EstadoProveedorIdentidadDto(proveedor.nombre(), disponible,
                proveedor.esFuenteOficial(), proveedor.esModoPrueba(),
                restantes == Integer.MAX_VALUE ? null : restantes, cupoReserva, horasReintentoLogin,
                disponible ? null : "No hay proveedor de identidad configurado: las identidades quedan PENDIENTES. "
                        + "Defina app.identidad.proveedor y su token (ver docs/verificacion.md).");
    }

    /** Cuántas consultas quedan en el plan según lo registrado aquí (Integer.MAX_VALUE si no hay límite). */
    public int consultasRestantes() {
        if (cupoRestanteInicial <= 0) {
            return Integer.MAX_VALUE;
        }
        long usadas = "MENSUAL".equalsIgnoreCase(cupoPeriodo)
                ? verificacionRepository.contarConsultasConsumidasDesde(proveedor.nombre(),
                        java.time.LocalDate.now().withDayOfMonth(1).atStartOfDay(), CODIGOS_SIN_CONSUMO)
                : verificacionRepository.contarConsultasConsumidas(proveedor.nombre(), CODIGOS_SIN_CONSUMO);
        return (int) Math.max(0, cupoRestanteInicial - usadas);
    }

    private record DatosCliente(Long clienteId, String dni, String nombres, String apellidos, String email) {
    }

    /**
     * Ejecuta una verificación. Sin @Transactional a propósito: la llamada al proveedor
     * (red, hasta varios segundos) no debe mantener abierta una transacción de base de datos.
     *
     * @param solicitanteId usuario que la pidió (null si fue automática al registrarse)
     */
    public VerificacionIdentidadDto verificar(Long clienteId, Long solicitanteId) {
        return verificar(clienteId, solicitanteId, null);
    }

    /**
     * @param digitoDeclarado dígito verificador que el cliente leyó de su DNI (el carácter después del guion).
     *                        Si se envía y el proveedor lo devuelve, también se compara.
     */
    public VerificacionIdentidadDto verificar(Long clienteId, Long solicitanteId, String digitoDeclarado) {
        DatosCliente c = clienteRepository.findWithUsuarioById(clienteId)
                .map(cl -> new DatosCliente(cl.getId(), cl.getUsuario().getDni(), cl.getUsuario().getNombres(),
                        cl.getUsuario().getApellidos(), cl.getUsuario().getEmail()))
                .orElseThrow(() -> new RecursoNoEncontradoException("CLIENTE_NO_ENCONTRADO", "No existe el cliente"));

        EstadoIdentidad estado;
        String codigo;
        String detalle;
        String operacion = null;

        if (!ValidadorDni.esValido(c.dni())) {
            estado = EstadoIdentidad.RECHAZADO;
            codigo = "DNI_FORMATO_INVALIDO";
            detalle = "El DNI no tiene un formato válido (8 dígitos)";
        } else {
            ResultadoConsultaIdentidad r = proveedor.consultar(c.dni());
            operacion = r.idOperacion();
            codigo = r.codigo();
            switch (r.tipo()) {
                case NO_CONFIGURADO -> {
                    estado = EstadoIdentidad.PENDIENTE;
                    detalle = r.mensaje();
                }
                case ERROR -> {
                    estado = EstadoIdentidad.ERROR_CONSULTA;
                    detalle = r.mensaje();
                }
                case NO_ENCONTRADO -> {
                    if (proveedor.noEncontradoEsConcluyente()) {
                        estado = EstadoIdentidad.RECHAZADO;
                        detalle = "El DNI no figura en la fuente de identidad consultada";
                    } else {
                        // Las fuentes públicas no tienen a todas las personas: no se rechaza
                        estado = EstadoIdentidad.PENDIENTE;
                        codigo = "SIN_DATOS_EN_FUENTE";
                        detalle = "El DNI no figura en las fuentes públicas consultadas; requiere verificación manual";
                    }
                }
                default -> {
                    boolean nombresOk = ComparadorNombres.coinciden(c.nombres(), c.apellidos(),
                            r.nombres(), r.apellidoPaterno(), r.apellidoMaterno());
                    Boolean digitoOk = compararDigito(digitoDeclarado, r.digitoVerificador());
                    if (!nombresOk) {
                        estado = EstadoIdentidad.RECHAZADO;
                        codigo = "NOMBRES_NO_COINCIDEN";
                        detalle = "Los nombres o apellidos registrados no coinciden con la fuente consultada";
                    } else if (Boolean.FALSE.equals(digitoOk)) {
                        estado = EstadoIdentidad.RECHAZADO;
                        codigo = "DIGITO_NO_COINCIDE";
                        detalle = "El dígito verificador ingresado no corresponde al DNI";
                    } else {
                        estado = EstadoIdentidad.VERIFICADO;
                        codigo = Boolean.TRUE.equals(digitoOk) ? "NOMBRES_Y_DIGITO_COINCIDEN" : "NOMBRES_COINCIDEN";
                        detalle = (Boolean.TRUE.equals(digitoOk)
                                ? "Nombres, apellidos y dígito verificador coinciden"
                                : "Nombres y apellidos coinciden (sin dígito verificador)")
                                + (proveedor.esFuenteOficial() ? " con la fuente oficial" : " con fuentes públicas (no RENIEC)");
                    }
                }
            }
        }

        VerificacionIdentidad v = new VerificacionIdentidad();
        v.setCliente(clienteRepository.getReferenceById(c.clienteId()));
        v.setProveedor(proveedor.nombre());
        v.setModoPrueba(proveedor.esModoPrueba());
        v.setEstado(estado);
        v.setIdOperacion(operacion);
        v.setCodigoResultado(codigo);
        v.setDetalle(detalle);
        if (solicitanteId != null) {
            v.setSolicitadoPor(usuarioRepository.getReferenceById(solicitanteId));
        }
        v = verificacionRepository.save(v);

        // Auditoría y log sin el DNI completo
        auditoria.registrar(c.email(), "IDENTIDAD_" + estado.name(), "Cliente", c.clienteId(),
                "DNI " + ValidadorDni.enmascarar(c.dni()) + " · " + proveedor.nombre()
                        + (proveedor.esModoPrueba() ? " (PRUEBA)" : "") + " · " + codigo);
        log.info("Verificación de identidad cliente {} -> {} ({})", c.clienteId(), estado, codigo);
        return dto(v);
    }

    /** null si no se puede comparar (no se ingresó o el proveedor no lo devuelve). */
    static Boolean compararDigito(String declarado, String oficial) {
        if (declarado == null || declarado.isBlank() || oficial == null || oficial.isBlank()) {
            return null;
        }
        return declarado.trim().equalsIgnoreCase(oficial.trim());
    }

    /** Proveedor con el que se guardan las verificaciones hechas por una persona. */
    static final String PROVEEDOR_MANUAL = "MANUAL (analista)";

    /**
     * Verificación MANUAL: un analista o administrador confirma (o rechaza) la identidad revisando el
     * documento original. Queda registrada como tal, con su responsable y su motivo; nunca se hace pasar
     * por una consulta a RENIEC.
     */
    @Transactional
    public VerificacionIdentidadDto registrarManual(Long clienteId, Long revisorId, VerificacionManualRequest req) {
        if (req.resultado() != EstadoIdentidad.VERIFICADO && req.resultado() != EstadoIdentidad.RECHAZADO) {
            throw new DatosInvalidosException("RESULTADO_INVALIDO", "El resultado debe ser VERIFICADO o RECHAZADO");
        }
        Cliente c = clienteRepository.findWithUsuarioById(clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException("CLIENTE_NO_ENCONTRADO", "No existe el cliente"));
        VerificacionIdentidad v = new VerificacionIdentidad();
        v.setCliente(c);
        v.setProveedor(PROVEEDOR_MANUAL);
        v.setModoPrueba(false);
        v.setEstado(req.resultado());
        v.setCodigoResultado("REVISION_MANUAL");
        v.setDetalle(req.observacion().trim());
        v.setSolicitadoPor(usuarioRepository.getReferenceById(revisorId));
        v = verificacionRepository.save(v);
        auditoria.registrar("IDENTIDAD_MANUAL_" + req.resultado().name(), "Cliente", c.getId(),
                "DNI " + ValidadorDni.enmascarar(c.getUsuario().getDni()) + " · " + req.observacion().trim());
        return dto(v);
    }

    /**
     * Reintento al INICIAR SESIÓN: si la identidad del cliente sigue PENDIENTE o con error de consulta y
     * ya pasaron las horas configuradas desde el último intento, se vuelve a consultar al proveedor.
     * No consulta si el proveedor no está configurado, si la identidad ya fue verificada o rechazada
     * (eso lo resuelve el cliente o un analista), ni más de una vez por ventana (protege la cuota contratada).
     *
     * @return el resultado si se consultó; vacío si no correspondía
     */
    public Optional<VerificacionIdentidadDto> reintentarEnLogin(Long usuarioId) {
        if (!proveedor.disponible() || horasReintentoLogin <= 0) {
            return Optional.empty();
        }
        if (consultasRestantes() <= cupoReserva) {
            return Optional.empty();   // se protege el cupo del plan: queda para registros y para el analista
        }
        Optional<Cliente> cliente = clienteRepository.findByUsuarioId(usuarioId);
        if (cliente.isEmpty()) {
            return Optional.empty();   // personal interno: no tiene verificación de identidad
        }
        Long clienteId = cliente.get().getId();
        Optional<VerificacionIdentidad> ultima = verificacionRepository.findFirstByClienteIdOrderByFechaConsultaDesc(clienteId);
        if (ultima.isPresent()) {
            if (SIN_DATOS_EN_FUENTE.equals(ultima.get().getCodigoResultado())) {
                return Optional.empty();
            }
            boolean pendiente = ultima.get().getEstado() == EstadoIdentidad.PENDIENTE
                    || ultima.get().getEstado() == EstadoIdentidad.ERROR_CONSULTA;
            boolean vencido = ultima.get().getFechaConsulta().isBefore(LocalDateTime.now().minusHours(horasReintentoLogin))
                    || PROVEEDOR_NO_CONFIGURADO.equals(ultima.get().getCodigoResultado());
            if (!pendiente || !vencido) {
                return Optional.empty();
            }
        }
        return Optional.of(verificar(clienteId, null, null));
    }

    @Transactional(readOnly = true)
    public VerificacionIdentidadDto ultima(Long clienteId) {
        return verificacionRepository.findFirstByClienteIdOrderByFechaConsultaDesc(clienteId).map(this::dto).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<VerificacionIdentidadDto> historial(Long clienteId) {
        return verificacionRepository.findTop10ByClienteIdOrderByFechaConsultaDesc(clienteId).stream().map(this::dto).toList();
    }

    VerificacionIdentidadDto dto(VerificacionIdentidad v) {
        return new VerificacionIdentidadDto(v.getId(), v.getEstado().name(), v.getProveedor(), v.isModoPrueba(),
                v.getIdOperacion(), v.getCodigoResultado(), v.getDetalle(), mensajeCliente(v), v.getFechaConsulta());
    }

    private static String mensajeCliente(VerificacionIdentidad v) {
        if (PROVEEDOR_MANUAL.equals(v.getProveedor())) {
            return v.getEstado() == EstadoIdentidad.VERIFICADO
                    ? "Un analista verificó tu identidad revisando tu documento."
                    : "Un analista no pudo confirmar tu identidad: " + v.getDetalle();
        }
        String prueba = v.isModoPrueba() ? " (resultado de PRUEBA, sin validez)" : "";
        return switch (v.getEstado()) {
            case VERIFICADO -> (v.getProveedor() != null && v.getProveedor().contains("no RENIEC")
                    ? "Tus datos coinciden con una fuente pública de consulta. No es una verificación oficial de RENIEC"
                    : v.getProveedor() != null && v.getProveedor().startsWith("RENIEC")
                    ? "Tu identidad fue verificada con RENIEC"
                    : "Tu identidad fue verificada") + prueba + ".";
            case RECHAZADO -> "DIGITO_NO_COINCIDE".equals(v.getCodigoResultado())
                    ? "El dígito verificador no corresponde a tu DNI. Revísalo (es el carácter después del guion) e inténtalo otra vez."
                    : "No pudimos confirmar tu identidad con los datos registrados" + prueba
                    + ". Revisa que tus nombres y apellidos estén escritos como en tu DNI.";
            case ERROR_CONSULTA -> "La consulta de identidad no se pudo completar. Puedes volver a intentarlo más tarde.";
            case PENDIENTE -> "SIN_DATOS_EN_FUENTE".equals(v.getCodigoResultado())
                    ? "Tu DNI no figura en las fuentes públicas consultadas; un analista verificará tu identidad."
                    : PROVEEDOR_NO_CONFIGURADO.equals(v.getCodigoResultado())
                    ? "La verificación automática de tu identidad aún no estaba disponible. Pulsa «Reintentar identidad» o un analista la revisará."
                    : "Tu identidad está pendiente de verificación.";
        };
    }
}
