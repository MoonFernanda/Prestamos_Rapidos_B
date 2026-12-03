package com.proyecto.prestamos.config;

import com.proyecto.prestamos.dto.DatosDocumentoRequest;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.entity.enums.TipoServicio;
import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.RevisionDocumento;
import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import com.proyecto.prestamos.repository.RevisionDocumentoRepository;
import com.proyecto.prestamos.repository.UsuarioRepository;
import com.proyecto.prestamos.service.UsuarioSistemaService;
import com.proyecto.prestamos.repository.DocumentoSolicitudRepository;
import com.proyecto.prestamos.repository.SolicitudPrestamoRepository;
import com.proyecto.prestamos.service.AlmacenamientoArchivosService;
import com.proyecto.prestamos.service.DocumentoService;
import com.proyecto.prestamos.util.PdfDemo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Entorno académico: las solicitudes en curso que se crearon ANTES de exigir documentos
 * (por ejemplo, las 5 solicitudes de prueba) reciben una boleta y un recibo de DEMOSTRACIÓN
 * generados como PDF, para que el analista pueda verificarlos y continuar el flujo.
 * Las solicitudes nuevas siempre traen los documentos reales que sube el cliente.
 */
@Slf4j
@Component
@Order(4)
@RequiredArgsConstructor
public class DocumentosDemoInitializer implements CommandLineRunner {

    private static final DateTimeFormatter PERIODO = DateTimeFormatter.ofPattern("MMMM yyyy", new Locale("es", "PE"));

    private final SolicitudPrestamoRepository solicitudRepository;
    private final DocumentoSolicitudRepository documentoRepository;
    private final DocumentoService documentoService;
    private final AlmacenamientoArchivosService almacenamiento;
    private final RevisionDocumentoRepository revisionRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioSistemaService usuarioSistema;

    private static final java.util.Set<EstadoSolicitud> CON_DOCUMENTOS_VALIDADOS =
            java.util.Set.of(EstadoSolicitud.APROBADA, EstadoSolicitud.DESEMBOLSADA);

    @Override
    @Transactional
    public void run(String... args) {
        // Solicitudes en curso (todas) + las de las cuentas de demostración en cualquier estado
        List<SolicitudPrestamo> enCurso = new java.util.ArrayList<>(solicitudRepository.findAll().stream()
                .filter(x -> esDemo(x) || List.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.EN_EVALUACION,
                        EstadoSolicitud.OBSERVADA).contains(x.getEstado()))
                .toList());
        int generadas = 0;
        for (SolicitudPrestamo s : enCurso) {
            var existentes = documentoRepository.findBySolicitudIdOrderByTipoAsc(s.getId());
            boolean tieneBoleta = existentes.stream().anyMatch(d -> d.getTipo() == TipoDocumento.BOLETA_PAGO);
            boolean tieneRecibo = existentes.stream().anyMatch(d -> d.getTipo() == TipoDocumento.RECIBO_SERVICIO);
            // Cuentas reales: solo si no tienen ningún documento. Cuentas de demostración: completa lo que falte.
            if ((tieneBoleta && tieneRecibo) || (!esDemo(s) && !existentes.isEmpty())) {
                if (esDemo(s)) {
                    restaurarArchivosFaltantes(s, existentes);
                }
                validarSiCorresponde(s);
                continue;
            }
            Usuario u = s.getCliente().getUsuario();
            String titular = u.getNombres() + " " + u.getApellidos();
            // Datos "declarados" iguales a los del PDF de demostración; el revisor los confirma
            if (!tieneBoleta) {
                String empleador = s.getTipoIngresoEfectivo().esFormal()
                        ? "Empresa Demo S.A.C. (ficticia)" : "Negocio / trabajo independiente (ficticio)";
                documentoService.adjuntar(s, TipoDocumento.BOLETA_PAGO,
                        almacenamiento.validar(boleta(s), "boleta-pago-demo.pdf", "Boleta de pago"),
                        new DatosDocumentoRequest(null, null,
                                YearMonth.from(s.getFechaSolicitud()).minusMonths(1).toString(),
                                empleador, s.getIngresoDeclarado(), titular, null, null, null));
            }
            if (!tieneRecibo) {
                documentoService.adjuntar(s, TipoDocumento.RECIBO_SERVICIO,
                        almacenamiento.validar(recibo(s), "recibo-luz-demo.pdf", "Recibo de luz"),
                        new DatosDocumentoRequest(TipoServicio.LUZ, s.getFechaSolicitud().toLocalDate().minusDays(10),
                                null, null, null, titular, s.getCliente().getDireccion(), true, null));
            }
            documentoRepository.flush();
            validarSiCorresponde(s);
            generadas++;
        }
        if (generadas > 0) {
            log.info("Se generaron documentos de demostración para {} solicitud(es) existentes.", generadas);
        }
    }

    /**
     * Los registros están en la base de datos pero el archivo vive en el disco (carpeta "almacenamiento"): si esa
     * carpeta se perdió (p. ej. se reemplazó el proyecto), los documentos de demostración se vuelven a generar
     * en la misma ruta para que se puedan abrir.
     */
    private void restaurarArchivosFaltantes(SolicitudPrestamo s, List<DocumentoSolicitud> docs) {
        for (DocumentoSolicitud d : docs) {
            if (d.getFechaEliminacionArchivo() != null || almacenamiento.existe(d.getNombreAlmacenado())) {
                continue;
            }
            byte[] pdf = d.getTipo() == TipoDocumento.BOLETA_PAGO ? boleta(s) : recibo(s);
            almacenamiento.restaurar(d.getNombreAlmacenado(), pdf);
            var v = almacenamiento.validar(pdf, d.getNombreOriginal(), d.getTipo().getDescripcion());
            d.setHashSha256(v.sha256());
            d.setTamanioBytes((long) pdf.length);
            documentoRepository.save(d);
            log.info("Documento de demostración restaurado: {} de la solicitud {}", d.getTipo(), s.getId());
        }
    }

    private static boolean esDemo(SolicitudPrestamo s) {
        String email = s.getCliente().getUsuario().getEmail();
        return email != null && email.toLowerCase().endsWith("@demo.com");
    }

    /**
     * Cuentas de demostración: si la solicitud ya fue APROBADA o DESEMBOLSADA, sus documentos coinciden con
     * lo declarado y quedan VALIDADOS. En cualquier otro estado quedan PENDIENTES (en revisión).
     */
    private void validarSiCorresponde(SolicitudPrestamo s) {
        if (!esDemo(s) || !CON_DOCUMENTOS_VALIDADOS.contains(s.getEstado())) {
            return;
        }
        var revisor = usuarioRepository.findByEmailIgnoreCase("analista@demo.com").orElseGet(usuarioSistema::obtener);
        for (DocumentoSolicitud d : documentoRepository.findBySolicitudIdOrderByTipoAsc(s.getId())) {
            if (d.getEstadoVerificacion() != EstadoDocumento.PENDIENTE) {
                continue;
            }
            d.setEstadoVerificacion(EstadoDocumento.VALIDADO);
            d.setVerificador(revisor);
            d.setFechaVerificacion(java.time.LocalDateTime.now());
            d.setObservacion(null);
            documentoRepository.save(d);
            RevisionDocumento r = new RevisionDocumento();
            r.setDocumento(d);
            r.setEstadoAnterior(EstadoDocumento.PENDIENTE);
            r.setEstadoNuevo(EstadoDocumento.VALIDADO);
            r.setMotivo("Los datos del documento coinciden con lo declarado (ejemplo)");
            r.setRevisor(revisor);
            revisionRepository.save(r);
        }
    }

    private byte[] boleta(SolicitudPrestamo s) {
        Cliente c = s.getCliente();
        Usuario u = c.getUsuario();
        BigDecimal neto = s.getIngresoDeclarado();
        BigDecimal bruto = neto.divide(new BigDecimal("0.87"), 2, RoundingMode.HALF_UP);
        BigDecimal descuentos = bruto.subtract(neto);
        String periodo = PERIODO.format(s.getFechaSolicitud().toLocalDate().minusMonths(1));
        return PdfDemo.generar("BOLETA DE PAGO DE REMUNERACIONES",
                "Empresa Demo S.A.C. (ficticia) - RUC 20000000001",
                List.of(
                        new String[]{"Trabajador", u.getNombreCompleto().toUpperCase()},
                        new String[]{"DNI", u.getDni()},
                        new String[]{"Cargo", texto(c.getOcupacion())},
                        new String[]{"Periodo", periodo},
                        new String[]{"Remuneración bruta", "S/ " + monto(bruto)},
                        new String[]{"Descuentos (AFP / ONP)", "S/ " + monto(descuentos)},
                        new String[]{"Neto a pagar", "S/ " + monto(neto)}),
                "El neto a pagar coincide con el ingreso declarado en la solicitud.");
    }

    private byte[] recibo(SolicitudPrestamo s) {
        Cliente c = s.getCliente();
        Usuario u = c.getUsuario();
        LocalDate emision = s.getFechaSolicitud().toLocalDate().minusDays(10);
        return PdfDemo.generar("RECIBO DE ENERGÍA ELÉCTRICA",
                "Electro Demo S.A.A. (ficticia) - Servicio público de electricidad",
                List.of(
                        new String[]{"Titular del suministro", u.getNombreCompleto().toUpperCase()},
                        new String[]{"DNI", u.getDni()},
                        new String[]{"Dirección del suministro", texto(c.getDireccion())},
                        new String[]{"N° de suministro", String.valueOf(1_000_000 + c.getId())},
                        new String[]{"Periodo facturado", PERIODO.format(emision.minusMonths(1))},
                        new String[]{"Consumo", "128 kWh"},
                        new String[]{"Total a pagar", "S/ 86.40"}),
                "La dirección del suministro sustenta el domicilio actual del cliente.");
    }

    private static String monto(BigDecimal v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    private static String texto(String v) {
        return v == null || v.isBlank() ? "No registrado" : v;
    }
}
