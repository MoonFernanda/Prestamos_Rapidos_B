package com.proyecto.prestamos.config;

import com.proyecto.prestamos.entity.*;
import com.proyecto.prestamos.entity.enums.*;
import com.proyecto.prestamos.repository.*;
import com.proyecto.prestamos.service.AuditoriaService;
import com.proyecto.prestamos.service.EvaluacionService;
import com.proyecto.prestamos.service.SolicitudService;
import com.proyecto.prestamos.service.UsuarioSistemaService;
import com.proyecto.prestamos.util.CalculadoraFinanciera;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Entorno académico: carga solicitudes de ejemplo en TODOS los estados (pendientes, en evaluación, observadas,
 * recomendadas, aprobadas, rechazadas y desembolsadas con cuotas pagadas y vencidas) y de los tres tipos de
 * ingreso (dependiente, cachuelos y emprendedor con aval), para poder probar todos los paneles.
 * <p>
 * Las evaluaciones usan el motor de riesgo real con los JSON simulados de SBS y Buró, así que los resultados
 * (p. ej. rechazo automático por riesgo ALTO) son los que daría el sistema. Es idempotente: si ya existe el
 * cliente 62000001 no vuelve a cargar nada. Se desactiva con app.demo.solicitudes-ejemplo=false.
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class SolicitudesEjemploInitializer implements CommandLineRunner {

    private static final String PASSWORD_DEMO = "Demo2026!";

    /** Una solicitud de ejemplo. 'destino' es el estado al que se quiere llegar. */
    private record Caso(String dni, String nombres, String apellidos, String email, String celular, String direccion,
                        String ocupacion, String ingreso, TipoIngreso tipo, String monto, int plazo, String motivo,
                        EstadoSolicitud destino, List<ProductoAval> aval, String nota, int mesesDesembolso, int cuotasPagadas,
                        boolean unaVencida) {
    }

    private final PlatformTransactionManager txManager;
    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final SolicitudPrestamoRepository solicitudRepository;
    private final AnalisisRepository analisisRepository;
    private final DecisionComiteRepository decisionRepository;
    private final PrestamoRepository prestamoRepository;
    private final PagoRepository pagoRepository;
    private final SolicitudService solicitudService;
    private final EvaluacionService evaluacionService;
    private final UsuarioSistemaService usuarioSistema;
    private final AuditoriaService auditoria;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.demo.solicitudes-ejemplo:true}")
    private boolean habilitado;
    @Value("${app.prestamo.tea-base}")
    private BigDecimal teaBase;

    @Override
    public void run(String... args) {
        if (!habilitado || rolRepository.count() == 0 || usuarioRepository.existsByDni("62000001")) {
            return;
        }
        TransactionTemplate tx = new TransactionTemplate(txManager);
        int creadas = 0;
        for (Caso c : casos()) {
            try {
                tx.executeWithoutResult(status -> cargar(c));
                creadas++;
            } catch (RuntimeException e) {
                log.warn("No se pudo cargar la solicitud de ejemplo de {} {}: {}", c.nombres(), c.apellidos(), e.getMessage());
            }
        }
        log.info("Solicitudes de ejemplo cargadas: {} (contraseña de sus cuentas: {})", creadas, PASSWORD_DEMO);
    }

    private List<Caso> casos() {
        return List.of(
                new Caso("62000001", "Andrea Paola", "Villanueva Sánchez", "andrea.villanueva@demo.com", "987100001",
                        "Av. Arequipa 1450, Lince, Lima", "Contadora", "2800.00", TipoIngreso.DEPENDIENTE, "800.00", 6,
                        "Capital de trabajo - útiles para mi oficina", EstadoSolicitud.DESEMBOLSADA, null,
                        "Aprobada por el comité: buen historial en SBS y Buró.", 3, 2, false),
                new Caso("62000002", "Diego Alonso", "Carrasco León", "diego.carrasco@demo.com", "987100002",
                        "Jr. Cusco 340, Breña, Lima", "Ingeniero de redes", "4500.00", TipoIngreso.DEPENDIENTE, "5000.00", 18,
                        "Mejora del hogar - remodelación de cocina", EstadoSolicitud.DESEMBOLSADA, null,
                        "Aprobada por el comité. Tiene una cuota vencida.", 4, 2, true),
                new Caso("62000003", "Karen Lizeth", "Mamani Quispe", "karen.mamani@demo.com", "987100003",
                        "Psje. Los Pinos 88, Comas, Lima", "Peluquera (cachuelos)", "1800.00", TipoIngreso.CACHUELOS, "2000.00", 12,
                        "Equipos para emprendimiento - secadoras y sillón", EstadoSolicitud.APROBADA, null,
                        "Aprobada por el comité; falta el desembolso.", 0, 0, false),
                new Caso("62000004", "Josué Daniel", "Espinoza Tapia", "josue.espinoza@demo.com", "987100004",
                        "Av. Universitaria 2200, San Miguel, Lima", "Vendedor de calzado", "2600.00", TipoIngreso.EMPRENDEDOR, "3500.00", 12,
                        "Capital de trabajo - compra de mercadería",
                        EstadoSolicitud.RECOMENDADA,
                        List.of(new ProductoAval("Zapatillas deportivas", 30, new BigDecimal("70.00")),
                                new ProductoAval("Zapatos de vestir", 20, new BigDecimal("95.00"))),
                        "El analista recomienda aprobar; el aval respalda parte del monto.", 0, 0, false),
                new Caso("62000005", "Milagros Andrea", "Chávez Romero", "milagros.chavez@demo.com", "987100005",
                        "Calle Los Olivos 120, Los Olivos, Lima", "Jefa de ventas", "5000.00", TipoIngreso.DEPENDIENTE, "9000.00", 24,
                        "Educación - maestría", EstadoSolicitud.EN_EVALUACION, null,
                        "Evaluada por el sistema; pendiente del analista.", 0, 0, false),
                new Caso("62000006", "Bryan Steven", "Acosta Luna", "bryan.acosta@demo.com", "987100006",
                        "Jr. Huallaga 55, Cercado de Lima, Lima", "Mototaxista (cachuelos)", "1500.00", TipoIngreso.CACHUELOS, "1200.00", 6,
                        "Otro - reparación de la moto", EstadoSolicitud.PENDIENTE, null,
                        "Recién enviada.", 0, 0, false),
                new Caso("62000007", "Yesenia Maribel", "Huamán Condori", "yesenia.huaman@demo.com", "987100007",
                        "Av. Perú 900, San Martín de Porres, Lima", "Secretaria", "2200.00", TipoIngreso.DEPENDIENTE, "3000.00", 12,
                        "Salud - tratamiento dental", EstadoSolicitud.OBSERVADA, null,
                        "Observada: la boleta no coincide con el ingreso declarado; debe aclararlo.", 0, 0, false),
                new Caso("62000008", "Cristian Eduardo", "Silva Portilla", "cristian.silva@demo.com", "987100008",
                        "Av. Canto Grande 700, San Juan de Lurigancho, Lima", "Dueño de bodega", "3000.00", TipoIngreso.EMPRENDEDOR, "4000.00", 12,
                        "Capital de trabajo - ampliar la bodega", EstadoSolicitud.RECHAZADA,
                        List.of(new ProductoAval("Gaseosas (cajas)", 40, new BigDecimal("30.00")),
                                new ProductoAval("Abarrotes surtidos", 1, new BigDecimal("800.00"))),
                        "El analista no recomendó y el comité rechazó: calificación SBS con problemas potenciales.", 0, 0, false),
                new Caso("62000009", "Nataly Soledad", "Benavides Arias", "nataly.benavides@demo.com", "987100009",
                        "Calle Tarapacá 45, Surquillo, Lima", "Asistente administrativa", "2500.00", TipoIngreso.DEPENDIENTE, "4000.00", 12,
                        "Consolidación de deudas", EstadoSolicitud.RECHAZADA, null,
                        "Rechazo automático por riesgo ALTO (calificación SBS deficiente).", 0, 0, false),
                new Caso("62000010", "Oscar Raúl", "Ticona Mamani", "oscar.ticona@demo.com", "987100010",
                        "Jr. Ayacucho 210, Villa El Salvador, Lima", "Albañil (cachuelos)", "1800.00", TipoIngreso.CACHUELOS, "2500.00", 12,
                        "Compra de herramientas de trabajo", EstadoSolicitud.RECHAZADA, null,
                        "Rechazo automático por riesgo ALTO (dudoso en SBS).", 0, 0, false),
                new Caso("62000011", "Patricia Elena", "Lozano Farfán", "patricia.lozano@demo.com", "987100011",
                        "Av. Brasil 1800, Jesús María, Lima", "Diseñadora gráfica", "3000.00", TipoIngreso.DEPENDIENTE, "5000.00", 18,
                        "Equipos para emprendimiento", EstadoSolicitud.RECHAZADA, null,
                        "Rechazo automático por riesgo ALTO (pérdida en SBS).", 0, 0, false),
                new Caso("62000012", "Gabriel Antonio", "Montes Zavaleta", "gabriel.montes@demo.com", "987100012",
                        "Av. La Marina 3100, Pueblo Libre, Lima", "Analista de sistemas", "3500.00", TipoIngreso.DEPENDIENTE, "400.00", 4,
                        "Otro - compra de un teléfono", EstadoSolicitud.APROBADA, null,
                        "Aprobación automática: monto pequeño, sueldo suficiente y riesgo bajo.", 0, 0, false));
    }

    // ------------------------------------------------------------------ carga de un caso

    private void cargar(Caso c) {
        Rol rolCliente = rolRepository.findByNombre(Rol.CLIENTE).orElseThrow();
        Usuario u = usuarioRepository.findByDni(c.dni()).orElseGet(() -> {
            Usuario n = new Usuario();
            n.setDni(c.dni());
            n.setNombres(c.nombres());
            n.setApellidos(c.apellidos());
            n.setEmail(c.email());
            n.setPasswordHash(passwordEncoder.encode(PASSWORD_DEMO));
            n.setRol(rolCliente);
            n.setActivo(true);
            return usuarioRepository.save(n);
        });
        Cliente cliente = clienteRepository.findByUsuarioDni(c.dni()).orElseGet(() -> {
            Cliente n = new Cliente();
            n.setUsuario(u);
            n.setCelular(c.celular());
            n.setDireccion(c.direccion());
            n.setOcupacion(c.ocupacion());
            n.setIngresoMensual(new BigDecimal(c.ingreso()));
            n.setConsentimientoDatos(true);
            n.setFechaConsentimiento(LocalDateTime.now());
            return clienteRepository.save(n);
        });

        BigDecimal monto = new BigDecimal(c.monto());
        SolicitudPrestamo s = new SolicitudPrestamo();
        s.setCliente(cliente);
        s.setMonto(monto);
        s.setPlazoMeses(c.plazo());
        s.setMotivo(c.motivo());
        s.setIngresoDeclarado(new BigDecimal(c.ingreso()));
        s.setTipoIngreso(c.tipo());
        s.setIngresoReconocido(new BigDecimal(c.ingreso()).multiply(c.tipo().getFactor()).setScale(2, RoundingMode.HALF_UP));
        if (c.aval() != null) {
            s.getAvalProductos().addAll(c.aval());
        }
        s.setTasaEfectivaAnual(teaBase);
        s.setCuotaEstimada(CalculadoraFinanciera.cuotaFija(monto, teaBase, c.plazo()));
        s.setConsentimientoConsulta(true);
        s.setDeclaracionJurada(true);
        s.setDeclaracionJuradaFecha(LocalDateTime.now());
        s.setDeclaracionJuradaVersion(com.proyecto.prestamos.util.DeclaracionJurada.VERSION);
        s.setEstado(EstadoSolicitud.PENDIENTE);
        s = solicitudRepository.save(s);
        auditoria.registrar(u.getEmail(), "SOLICITUD_CREADA", "SolicitudPrestamo", s.getId(), "Solicitud de ejemplo por S/ " + monto);

        if (c.destino() == EstadoSolicitud.PENDIENTE) {
            return;
        }
        // Motor de riesgo real (SBS y Buró simulados). Puede rechazar o aprobar solo.
        evaluacionService.evaluarComoSistema(s.getId());
        if (s.getEstado() != EstadoSolicitud.EN_EVALUACION || c.destino() == EstadoSolicitud.EN_EVALUACION) {
            return;
        }
        Usuario analista = personal("analista@demo.com");
        Usuario aprobador = personal("aprobador@demo.com");
        switch (c.destino()) {
            case OBSERVADA -> {
                analisis(s, analista, Recomendacion.OBSERVAR, c.nota());
                solicitudService.cambiarEstado(s, EstadoSolicitud.OBSERVADA);
            }
            case RECOMENDADA -> {
                analisis(s, analista, Recomendacion.RECOMENDAR, c.nota());
                solicitudService.cambiarEstado(s, EstadoSolicitud.RECOMENDADA);
            }
            case APROBADA, DESEMBOLSADA -> {
                decision(s, aprobador, TipoDecision.APROBADA, c.nota());
                solicitudService.cambiarEstado(s, EstadoSolicitud.APROBADA);
                if (c.destino() == EstadoSolicitud.DESEMBOLSADA) {
                    desembolsar(s, u, c);
                }
            }
            case RECHAZADA -> {
                analisis(s, analista, Recomendacion.NO_RECOMENDAR, "No se recomienda: " + c.nota());
                solicitudService.cambiarEstado(s, EstadoSolicitud.NO_RECOMENDADA);
                decision(s, aprobador, TipoDecision.RECHAZADA, c.nota());
                solicitudService.cambiarEstado(s, EstadoSolicitud.RECHAZADA);
            }
            default -> {
            }
        }
    }

    private Usuario personal(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email).orElseGet(usuarioSistema::obtener);
    }

    private void analisis(SolicitudPrestamo s, Usuario analista, Recomendacion r, String obs) {
        Analisis a = new Analisis();
        a.setSolicitud(s);
        a.setAnalista(analista);
        a.setRecomendacion(r);
        a.setObservaciones(obs.length() > 1000 ? obs.substring(0, 1000) : obs);
        analisisRepository.save(a);
        auditoria.registrar(analista.getEmail(), "ANALISIS_REGISTRADO", "SolicitudPrestamo", s.getId(), r.name());
    }

    private void decision(SolicitudPrestamo s, Usuario aprobador, TipoDecision d, String justificacion) {
        DecisionComite dc = new DecisionComite();
        dc.setSolicitud(s);
        dc.setAprobador(aprobador);
        dc.setDecision(d);
        dc.setJustificacion(justificacion);
        decisionRepository.save(dc);
        auditoria.registrar(aprobador.getEmail(), "DECISION_" + d.name(), "SolicitudPrestamo", s.getId(), justificacion);
    }

    /** Préstamo vigente con cronograma: las primeras cuotas pagadas y, si se pide, una vencida. */
    private void desembolsar(SolicitudPrestamo s, Usuario cliente, Caso c) {
        LocalDate hoy = LocalDate.now();
        LocalDateTime desembolso = LocalDateTime.now().minusMonths(c.mesesDesembolso());
        Prestamo p = new Prestamo();
        p.setSolicitud(s);
        p.setMontoAprobado(s.getMonto());
        p.setTasaEfectivaAnual(s.getTasaEfectivaAnual());
        p.setPlazoMeses(s.getPlazoMeses());
        p.setCuotaMensual(s.getCuotaEstimada());
        p.setEstado(EstadoPrestamo.VIGENTE);
        p.setReferenciaDesembolso("SIM-EJEMPLO-" + c.dni());
        p.setFechaDesembolso(desembolso);
        var filas = CalculadoraFinanciera.cronograma(s.getMonto(), s.getTasaEfectivaAnual(), s.getPlazoMeses(),
                desembolso.toLocalDate().plusMonths(1));
        for (var f : filas) {
            Cuota q = new Cuota();
            q.setNumero(f.numero());
            q.setFechaVencimiento(f.fechaVencimiento());
            q.setMontoCapital(f.capital());
            q.setMontoInteres(f.interes());
            q.setMontoCuota(f.cuota());
            q.setSaldoCapital(f.saldo());
            if (f.numero() <= c.cuotasPagadas()) {
                q.setEstado(EstadoCuota.PAGADA);
                q.setFechaPago(f.fechaVencimiento().atTime(10, 0));
            } else if (f.fechaVencimiento().isBefore(hoy) && c.unaVencida()) {
                q.setEstado(EstadoCuota.VENCIDA);
            } else {
                q.setEstado(EstadoCuota.PENDIENTE);
            }
            p.agregarCuota(q);
        }
        p = prestamoRepository.saveAndFlush(p);
        for (Cuota q : p.getCuotas()) {
            if (q.getEstado() == EstadoCuota.PAGADA) {
                Pago pago = new Pago();
                pago.setCuota(q);
                pago.setMonto(q.getMontoCuota());
                pago.setEstado(EstadoPago.EXITOSO);
                pago.setReferenciaExterna("EJEMPLO-" + p.getId() + "-" + q.getNumero());
                pago.setMedioPago("Yape (simulado)");
                pago.setRegistradoPor(cliente);
                pago.setFechaPago(q.getFechaPago());
                pagoRepository.save(pago);
            }
        }
        solicitudService.cambiarEstado(s, EstadoSolicitud.DESEMBOLSADA);
        auditoria.registrar("DESEMBOLSO", "Prestamo", p.getId(), "Desembolso simulado de ejemplo de S/ " + p.getMontoAprobado());
    }
}
