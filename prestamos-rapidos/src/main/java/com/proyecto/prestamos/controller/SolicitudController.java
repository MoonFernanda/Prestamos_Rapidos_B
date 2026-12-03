package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.service.DeclaracionJuradaService;
import com.proyecto.prestamos.service.AutomatizacionService;
import jakarta.servlet.http.HttpServletRequest;
import com.proyecto.prestamos.service.ConstanciaIngresosService;
import com.proyecto.prestamos.service.ValidacionDesembolsoService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import com.proyecto.prestamos.validacion.FiltroSolicitudesValidator;
import com.proyecto.prestamos.validacion.SolicitudValidator;
import com.proyecto.prestamos.validacion.Validadores;
import com.proyecto.prestamos.validacion.VerificacionDocumentoValidator;
import org.springframework.web.bind.WebDataBinder;
import com.proyecto.prestamos.dto.*;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.service.AnalisisService;
import com.proyecto.prestamos.service.ComiteService;
import com.proyecto.prestamos.service.PrestamoService;
import com.proyecto.prestamos.service.SolicitudService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/solicitudes")
@RequiredArgsConstructor
public class SolicitudController {

    private final SolicitudService solicitudService;
    private final AnalisisService analisisService;
    private final ComiteService comiteService;
    private final PrestamoService prestamoService;
    private final SolicitudValidator solicitudValidator;
    private final FiltroSolicitudesValidator filtroValidator;
    private final VerificacionDocumentoValidator documentoValidator;
    private final ValidacionDesembolsoService validacionDesembolsoService;
    private final ConstanciaIngresosService constanciaService;
    private final DeclaracionJuradaService declaracionJuradaService;
    private final AutomatizacionService automatizacionService;

    /**
     * Spring Validator: se registran los validadores de este controlador. Se ejecutan junto con
     * las anotaciones (@NotNull, @Size...) cuando el parámetro lleva @Valid.
     */
    @InitBinder
    protected void initBinder(WebDataBinder binder) {
        Validadores.registrar(binder, solicitudValidator, filtroValidator, documentoValidator);
    }

    /** Cliente: sus solicitudes. Personal: todas, o filtradas con ?estado=PENDIENTE&estado=OBSERVADA */
    @GetMapping
    public List<SolicitudDto> listar(@Valid @ModelAttribute FiltroSolicitudes filtro) {
        return solicitudService.listar(filtro);
    }

    /**
     * RF04 + RF29: nueva solicitud (estado PENDIENTE) con sus documentos de sustento.
     * Petición multipart/form-data con tres partes:
     *   datos      -> JSON de SolicitudRequest (Content-Type: application/json)
     *   boletaPago -> PDF, JPG o PNG (máx. 5 MB)
     *   reciboServicio -> recibo de luz, agua o gas: PDF, JPG o PNG (máx. 5 MB)
     *   datosBoleta / datosRecibo -> (opcionales) JSON de DatosDocumentoRequest con lo que figura en cada documento
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENTE')")
    public SolicitudDto crear(@Valid @RequestPart("datos") SolicitudRequest request,
                              @RequestPart("boletaPago") MultipartFile boletaPago,
                              @RequestPart("reciboServicio") MultipartFile reciboServicio,
                              @Valid @RequestPart(value = "datosBoleta", required = false) DatosDocumentoRequest datosBoleta,
                              @Valid @RequestPart(value = "datosRecibo", required = false) DatosDocumentoRequest datosRecibo,
                              HttpServletRequest http) {
        SolicitudDto creada = solicitudService.crear(request, boletaPago, reciboServicio, datosBoleta, datosRecibo,
                http.getRemoteAddr());
        // Evaluación y decisión automáticas, en su propia transacción: si faltan datos de SBS/Buró,
        // la solicitud queda PENDIENTE para el analista y la creación NO se revierte.
        return automatizacionService.procesarNuevaSolicitud(creada);
    }

    /** Requisitos de la pasarela antes del desembolso (ubicación Perú, ingresos, domicilio, cuenta en soles). */
    @GetMapping("/{id}/validacion-desembolso")
    @PreAuthorize("hasAnyRole('ANALISTA','APROBADOR','ADMIN')")
    public ValidacionDesembolsoDto validacionDesembolso(@PathVariable Long id) {
        return validacionDesembolsoService.validar(id);
    }

    /** Declaración jurada aceptada por el cliente (PDF). */
    @GetMapping("/{id}/declaracion-jurada")
    public ResponseEntity<byte[]> declaracionJurada(@PathVariable Long id) {
        DeclaracionJuradaService.Pdf d = declaracionJuradaService.generar(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(d.nombreArchivo()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(d.contenido());
    }

    /** Constancia de ingresos verificados (PDF) a partir de la boleta validada. */
    @GetMapping("/{id}/constancia-ingresos")
    public ResponseEntity<byte[]> constanciaIngresos(@PathVariable Long id) {
        ConstanciaIngresosService.Constancia c = constanciaService.generar(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(c.nombreArchivo()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(c.pdf());
    }

    /** Cuota estimada antes de enviar la solicitud. */
    @GetMapping("/simular")
    @PreAuthorize("hasRole('CLIENTE')")
    public SimulacionDto simular(@RequestParam BigDecimal monto, @RequestParam int plazo,
                                 @RequestParam(required = false) BigDecimal ingresoMensual,
                                 @RequestParam(required = false) com.proyecto.prestamos.entity.enums.TipoIngreso tipoIngreso) {
        return solicitudService.simular(monto, plazo, ingresoMensual, tipoIngreso);
    }

    /** Expediente completo de la solicitud. */
    @GetMapping("/{id}")
    public SolicitudDetalleDto detalle(@PathVariable Long id) {
        return solicitudService.detalle(id);
    }

    /** RF13 / RF14: recomendación del analista. */
    @PostMapping("/{id}/analisis")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ANALISTA')")
    public AnalisisDto registrarAnalisis(@PathVariable Long id, @Valid @RequestBody AnalisisRequest request) {
        return analisisService.registrar(id, request);
    }

    /** RF16 / RF17: decisión del comité (dentro de su rango de montos) o de Gerencia (por encima). */
    @PostMapping("/{id}/decision")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('APROBADOR','ADMIN')")
    public DecisionDto decidir(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return comiteService.decidir(id, request);
    }

    /** RF18 / RF19: crear préstamo y desembolsar vía pasarela simulada. */
    @PostMapping("/{id}/desembolso")
    @PreAuthorize("hasRole('ADMIN')")
    public PrestamoDto desembolsar(@PathVariable Long id) {
        return prestamoService.desembolsar(id);
    }
}
