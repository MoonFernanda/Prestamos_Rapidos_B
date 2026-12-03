package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.*;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.exception.AccesoDenegadoException;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.exception.TransicionEstadoInvalidaException;
import com.proyecto.prestamos.repository.*;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.util.CalculadoraFinanciera;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.proyecto.prestamos.util.verificacion.NormalizadorTexto;

import java.time.LocalDate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Solicitudes de préstamo (RF04, RF05, RF22, RF27, RF29). */
@Service
@RequiredArgsConstructor
public class SolicitudService {

    private final SolicitudPrestamoRepository solicitudRepository;
    private final PrestamoRepository prestamoRepository;
    private final EvaluacionRiesgoRepository evaluacionRepository;
    private final AnalisisRepository analisisRepository;
    private final DecisionComiteRepository decisionRepository;
    private final ClienteService clienteService;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;
    private final DocumentoService documentoService;
    private final PoliticaCredito politica;
    private final AlmacenamientoArchivosService almacenamiento;

    @Value("${app.prestamo.tea-base}")
    private BigDecimal teaBase;
    @Value("${app.prestamo.tea-descuento-por-prestamo}")
    private BigDecimal teaDescuento;
    @Value("${app.prestamo.tea-minima}")
    private BigDecimal teaMinima;
    @Value("${app.prestamo.plazo-minimo}")
    private int plazoMinimo;
    @Value("${app.prestamo.plazo-maximo}")
    private int plazoMaximo;

    /** Cap. I: la TEA baja por cada préstamo que el cliente ya canceló. */
    public BigDecimal calcularTea(Long clienteId) {
        long cancelados = prestamoRepository.countBySolicitudClienteIdAndEstado(clienteId, EstadoPrestamo.CANCELADO);
        BigDecimal tea = teaBase.subtract(teaDescuento.multiply(BigDecimal.valueOf(cancelados)));
        return tea.max(teaMinima).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * @param ingresoMensual opcional: para previsualizar con el ingreso que el cliente está escribiendo
     *                       en el formulario (aún no guardado). Si no se envía, usa el de su perfil.
     */
    @Transactional(readOnly = true)
    public SimulacionDto simular(BigDecimal monto, int plazoMeses, BigDecimal ingresoMensual,
                                 com.proyecto.prestamos.entity.enums.TipoIngreso tipoIngreso) {
        validarMontoPlazo(monto, plazoMeses);
        Cliente cliente = clienteService.clienteActual();
        BigDecimal tea = calcularTea(cliente.getId());
        BigDecimal ingreso = ingresoMensual != null && ingresoMensual.signum() > 0 ? ingresoMensual : cliente.getIngresoMensual();
        return construirSimulacion(monto, plazoMeses, tea, politica.ingresoReconocido(ingreso, tipoIngreso));
    }

    /** Simulación pública (sin sesión): usa la TEA base y, si se indica, un ingreso de referencia. */
    public SimulacionDto simularPublico(BigDecimal monto, int plazoMeses, BigDecimal ingresoMensual) {
        validarMontoPlazo(monto, plazoMeses);
        return construirSimulacion(monto, plazoMeses, teaBase.setScale(2, RoundingMode.HALF_UP), ingresoMensual);
    }

    /** Única fuente de cálculo: la cuota, el total y el cronograma salen de CalculadoraFinanciera. */
    private SimulacionDto construirSimulacion(BigDecimal monto, int plazoMeses, BigDecimal tea, BigDecimal ingreso) {
        var filas = CalculadoraFinanciera.cronograma(monto, tea, plazoMeses, java.time.LocalDate.now().plusMonths(1));
        var cronograma = filas.stream().map(f -> new com.proyecto.prestamos.dto.CuotaSimuladaDto(
                f.numero(), f.fechaVencimiento(), f.capital(), f.interes(), f.cuota(), f.saldo())).toList();
        BigDecimal cuota = CalculadoraFinanciera.cuotaFija(monto, tea, plazoMeses);
        BigDecimal total = filas.stream().map(CalculadoraFinanciera.FilaCronograma::cuota)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal cuotaMaxima = null;
        boolean dentroDelLimite = true;
        String aviso = "Simulación referencial, no constituye aprobación.";
        if (ingreso != null && ingreso.signum() > 0) {
            cuotaMaxima = politica.cuotaMaximaPara(ingreso);
            var error = politica.errorCuotaSobreIngreso(cuota, ingreso);
            dentroDelLimite = error.isEmpty();
            aviso = error.orElse(aviso);
        }
        return new SimulacionDto(monto, plazoMeses, tea, cuota, total.subtract(monto), total,
                cuotaMaxima, dentroDelLimite, aviso, cronograma);
    }

    /**
     * RF04 + RF29: la solicitud nace en estado PENDIENTE y con sus dos documentos de sustento
     * (boleta de pago y recibo de luz). Si algo falla, no se guarda nada (ni la solicitud ni los archivos).
     */
    @Transactional
    public SolicitudDto crear(SolicitudRequest request, MultipartFile boletaPago, MultipartFile reciboServicio,
                              DatosDocumentoRequest datosBoleta, DatosDocumentoRequest datosRecibo, String ip) {
        validarMontoPlazo(request.monto(), request.plazoMeses());
        // Se validan los archivos ANTES de guardar cualquier cosa
        AlmacenamientoArchivosService.ArchivoValidado boleta =
                almacenamiento.validar(boletaPago, TipoDocumento.BOLETA_PAGO.getDescripcion());
        AlmacenamientoArchivosService.ArchivoValidado recibo =
                almacenamiento.validar(reciboServicio, TipoDocumento.RECIBO_SERVICIO.getDescripcion());
        Cliente cliente = clienteService.clienteActual();
        BigDecimal tea = calcularTea(cliente.getId());
        BigDecimal cuotaEstimada = CalculadoraFinanciera.cuotaFija(request.monto(), tea, request.plazoMeses());

        // La cuota mensual no puede exceder una fracción del ingreso (1/3 por defecto; ver PoliticaCredito)
        var tipoIngreso = request.tipoEfectivo();
        BigDecimal ingresoReconocido = politica.ingresoReconocido(request.ingresoMensual(), tipoIngreso);
        politica.errorCuotaSobreIngreso(cuotaEstimada, ingresoReconocido).ifPresent(motivo -> {
            throw new DatosInvalidosException("CUOTA_SUPERA_INGRESO", motivo);
        });

        SolicitudPrestamo s = new SolicitudPrestamo();
        s.setCliente(cliente);
        s.setMonto(request.monto().setScale(2, RoundingMode.HALF_UP));
        s.setPlazoMeses(request.plazoMeses());
        s.setMotivo(request.motivo().trim());
        s.setIngresoDeclarado(request.ingresoMensual().setScale(2, RoundingMode.HALF_UP));
        s.setTipoIngreso(tipoIngreso);
        s.setIngresoReconocido(ingresoReconocido);
        if (request.avalProductos() != null && tipoIngreso == com.proyecto.prestamos.entity.enums.TipoIngreso.EMPRENDEDOR) {
            for (var p : request.avalProductos()) {
                s.getAvalProductos().add(new com.proyecto.prestamos.entity.ProductoAval(
                        p.nombre().trim(), p.cantidad(), p.valorUnitario().setScale(2, RoundingMode.HALF_UP)));
            }
        }
        s.setTasaEfectivaAnual(tea);
        s.setCuotaEstimada(cuotaEstimada);
        s.setConsentimientoConsulta(request.consentimientoConsulta());
        // Declaración jurada: se guarda qué versión del texto aceptó, cuándo y desde qué IP
        s.setDeclaracionJurada(request.declaracionJurada());
        s.setDeclaracionJuradaFecha(java.time.LocalDateTime.now());
        s.setDeclaracionJuradaIp(ip == null || ip.length() <= 45 ? ip : ip.substring(0, 45));
        s.setDeclaracionJuradaVersion(com.proyecto.prestamos.util.DeclaracionJurada.VERSION);
        s.setEstado(EstadoSolicitud.PENDIENTE);
        s = solicitudRepository.save(s);

        documentoService.adjuntar(s, TipoDocumento.BOLETA_PAGO, boleta, datosBoleta);
        documentoService.adjuntar(s, TipoDocumento.RECIBO_SERVICIO, recibo, datosRecibo);

        auditoria.registrar("SOLICITUD_CREADA", "SolicitudPrestamo", s.getId(),
                "Solicitud " + Codigos.solicitud(s.getId(), s.getFechaSolicitud()) + " por S/ " + s.getMonto());
        return mapper.solicitud(s);
    }

    /** Cliente: solo sus solicitudes (RF22). Personal interno: todas o filtradas por estado. */
    @Transactional(readOnly = true)
    public List<SolicitudDto> listar(List<EstadoSolicitud> estados) {
        FiltroSolicitudes f = new FiltroSolicitudes();
        f.setEstado(estados);
        return listar(f);
    }

    /**
     * Listado con filtros ya validados (READ del CRUD). Primero se aplica la regla de acceso
     * (el cliente solo ve lo suyo) y después los filtros, para que un filtro nunca amplíe lo visible.
     */
    @Transactional(readOnly = true)
    public List<SolicitudDto> listar(FiltroSolicitudes f) {
        List<EstadoSolicitud> estados = f == null ? null : f.getEstado();
        List<SolicitudPrestamo> lista;
        if (usuarioActual.tieneRol(Rol.CLIENTE)) {
            Cliente cliente = clienteService.clienteActual();
            lista = solicitudRepository.findByClienteIdOrderByFechaSolicitudDesc(cliente.getId());
        } else {
            lista = (estados == null || estados.isEmpty())
                    ? solicitudRepository.findAllByOrderByFechaSolicitudDesc()
                    : solicitudRepository.findByEstadoInOrderByFechaSolicitudAsc(estados);
        }
        return lista.stream().map(mapper::solicitud).filter(s -> cumpleFiltro(s, f)).toList();
    }

    static boolean cumpleFiltro(SolicitudDto s, FiltroSolicitudes f) {
        if (f == null) {
            return true;
        }
        if (f.getEstado() != null && !f.getEstado().isEmpty()
                && f.getEstado().stream().noneMatch(e -> e.name().equals(s.estado()))) {
            return false;
        }
        if (f.getDni() != null && !f.getDni().isBlank()
                && (s.clienteDni() == null || !s.clienteDni().startsWith(f.getDni().trim()))) {
            return false;
        }
        if (f.getTexto() != null && !f.getTexto().isBlank()) {
            String t = NormalizadorTexto.normalizar(f.getTexto());
            String donde = NormalizadorTexto.normalizar(s.codigo() + " " + s.clienteNombre());
            if (!donde.contains(t)) {
                return false;
            }
        }
        LocalDate dia = s.fechaSolicitud() == null ? null : s.fechaSolicitud().toLocalDate();
        if (f.getDesde() != null && (dia == null || dia.isBefore(f.getDesde()))) {
            return false;
        }
        if (f.getHasta() != null && (dia == null || dia.isAfter(f.getHasta()))) {
            return false;
        }
        if (f.getMontoMin() != null && s.monto().compareTo(f.getMontoMin()) < 0) {
            return false;
        }
        if (f.getMontoMax() != null && s.monto().compareTo(f.getMontoMax()) > 0) {
            return false;
        }
        if (f.getRiesgo() != null && !f.getRiesgo().isBlank()) {
            String nivel = s.nivelRiesgo() == null ? "SIN_EVALUAR" : s.nivelRiesgo();
            return nivel.equals(f.getRiesgo());
        }
        return true;
    }

    /** Expediente completo (RF12, RF15). */
    @Transactional(readOnly = true)
    public SolicitudDetalleDto detalle(Long id) {
        SolicitudPrestamo s = obtener(id);
        verificarAcceso(s);
        return new SolicitudDetalleDto(
                mapper.solicitud(s),
                mapper.cliente(s.getCliente()),
                evaluacionRepository.findFirstBySolicitudIdOrderByFechaEvaluacionDesc(id).map(mapper::evaluacion).orElse(null),
                analisisRepository.findBySolicitudIdOrderByFechaDesc(id).stream().map(mapper::analisis).toList(),
                decisionRepository.findFirstBySolicitudIdOrderByFechaDesc(id).map(mapper::decision).orElse(null),
                prestamoRepository.findBySolicitudId(id).map(p -> mapper.prestamo(p, false)).orElse(null),
                documentoService.listarDto(id),
                new DeclaracionJuradaDto(Boolean.TRUE.equals(s.getDeclaracionJurada()),
                        s.getDeclaracionJuradaFecha(), s.getDeclaracionJuradaVersion()),
                accionesPermitidas(s));
    }

    public SolicitudPrestamo obtener(Long id) {
        return solicitudRepository.findWithClienteById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("SOLICITUD_NO_ENCONTRADA",
                        "No existe la solicitud con id " + id));
    }

    /** Un cliente solo puede ver sus propias solicitudes. */
    public void verificarAcceso(SolicitudPrestamo s) {
        if (usuarioActual.tieneRol(Rol.CLIENTE)
                && !s.getCliente().getUsuario().getEmail().equalsIgnoreCase(usuarioActual.email())) {
            throw new AccesoDenegadoException("La solicitud no pertenece al cliente autenticado");
        }
    }

    /** RF27: aplica una transición validando el flujo definido en EstadoSolicitud. */
    /** Solicitud como DTO (se usa tras la evaluación automática para devolver su estado final). */
    @Transactional(readOnly = true)
    public SolicitudDto dto(Long id) {
        return mapper.solicitud(obtener(id));
    }

    public void cambiarEstado(SolicitudPrestamo s, EstadoSolicitud destino) {
        if (s.getEstado() == destino) {
            return;
        }
        if (!s.getEstado().puedeCambiarA(destino)) {
            throw new TransicionEstadoInvalidaException(s.getEstado(), destino);
        }
        s.setEstado(destino);
    }

    private List<String> accionesPermitidas(SolicitudPrestamo s) {
        List<String> acciones = new ArrayList<>();
        EstadoSolicitud e = s.getEstado();
        boolean editable = e == EstadoSolicitud.PENDIENTE || e == EstadoSolicitud.EN_EVALUACION
                || e == EstadoSolicitud.OBSERVADA;
        // Los documentos también se pueden revisar con la solicitud APROBADA (p. ej. aprobación automática):
        // sin boleta y recibo validados la pasarela no desembolsa.
        boolean documentosEditables = editable || e == EstadoSolicitud.APROBADA;
        if (usuarioActual.tieneRol(Rol.CLIENTE) && documentosEditables) {
            acciones.add("REEMPLAZAR_DOCUMENTO");
        }
        if (documentosEditables && (usuarioActual.tieneRol(Rol.ANALISTA) || usuarioActual.tieneRol(Rol.ADMIN))) {
            acciones.add("VERIFICAR_DOCUMENTOS");
        }
        if (usuarioActual.tieneRol(Rol.ANALISTA)) {
            if (editable) {
                acciones.add("EVALUAR");
            }
            if ((e == EstadoSolicitud.EN_EVALUACION || e == EstadoSolicitud.OBSERVADA)
                    && evaluacionRepository.findFirstBySolicitudIdOrderByFechaEvaluacionDesc(s.getId()).isPresent()) {
                acciones.add("REGISTRAR_ANALISIS");
            }
        }
        // Rango del comité: decide el Aprobador hasta su tope; por encima decide Gerencia (Administrador)
        boolean leCorrespondeDecidir = switch (politica.nivelAprobacion(s.getMonto())) {
            case COMITE -> usuarioActual.tieneRol(Rol.APROBADOR);
            case GERENCIA -> usuarioActual.tieneRol(Rol.ADMIN);
        };
        if (leCorrespondeDecidir) {
            if (e == EstadoSolicitud.RECOMENDADA) {
                acciones.add("APROBAR");
                acciones.add("RECHAZAR");
            } else if (e == EstadoSolicitud.NO_RECOMENDADA) {
                acciones.add("RECHAZAR");
            }
        }
        if (usuarioActual.tieneRol(Rol.ADMIN) && e == EstadoSolicitud.APROBADA) {
            acciones.add("DESEMBOLSAR");
        }
        return acciones;
    }

    private void validarMontoPlazo(BigDecimal monto, int plazo) {
        if (monto == null || monto.signum() <= 0) {
            throw new DatosInvalidosException("MONTO_INVALIDO", "El monto debe ser mayor a 0");
        }
        if (plazo < plazoMinimo || plazo > plazoMaximo) {
            throw new DatosInvalidosException("PLAZO_INVALIDO",
                    "El plazo debe estar entre " + plazoMinimo + " y " + plazoMaximo + " meses");
        }
    }
}
