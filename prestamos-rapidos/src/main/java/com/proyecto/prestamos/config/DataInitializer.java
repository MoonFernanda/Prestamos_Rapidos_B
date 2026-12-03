package com.proyecto.prestamos.config;

import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.repository.ClienteRepository;
import com.proyecto.prestamos.repository.RolRepository;
import com.proyecto.prestamos.repository.SolicitudPrestamoRepository;
import com.proyecto.prestamos.repository.UsuarioRepository;
import com.proyecto.prestamos.util.CalculadoraFinanciera;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Datos iniciales de PRUEBA (solo entorno académico). Se cargan una sola vez,
 * cuando la tabla de roles está vacía.
 *
 * Contraseña de todos los usuarios de prueba: Demo2026!
 *   cliente@demo.com   (DNI 12345678)  -> riesgo BAJO
 *   maria@demo.com     (DNI 23456789)  -> riesgo MEDIO (CPP, 15 días de atraso)
 *   carlos@demo.com    (DNI 34567890)  -> riesgo ALTO (DEF, 75 días de atraso)
 *   ana@demo.com       (DNI 45678901)  -> riesgo MEDIO (ratio cuota/ingreso alto)
 *   luis@demo.com      (DNI 56789012)  -> sin reporte en el Buró (prueba de error 404)
 *   analista@demo.com  (DNI 40000001)
 *   aprobador@demo.com (DNI 40000002)
 *   admin@demo.com     (DNI 40000003)
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    public static final String PASSWORD_DEMO = "Demo2026!";

    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final SolicitudPrestamoRepository solicitudRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.prestamo.tea-base}")
    private BigDecimal teaBase;

    /** Solo desarrollo: si es true, al iniciar vuelve a poner la contraseña Demo2026! a los usuarios @demo.com. */
    @Value("${app.demo.restablecer-claves:false}")
    private boolean restablecerClaves;

    @Override
    @Transactional
    public void run(String... args) {
        if (restablecerClaves) {
            String hashDemo = passwordEncoder.encode(PASSWORD_DEMO);
            int n = 0;
            for (Usuario u : usuarioRepository.findAll()) {
                if (u.getEmail() != null && u.getEmail().toLowerCase().endsWith("@demo.com")) {
                    u.setPasswordHash(hashDemo);
                    u.setActivo(true);
                    usuarioRepository.save(u);
                    n++;
                }
            }
            log.warn("app.demo.restablecer-claves=true: se restableció la contraseña de {} usuario(s) @demo.com. Desactívalo después.", n);
        }
        if (rolRepository.count() > 0) {
            log.info("Datos iniciales ya cargados; no se vuelven a insertar.");
            return;
        }
        Rol cliente = rolRepository.save(new Rol(Rol.CLIENTE, "Cliente de la plataforma"));
        Rol analista = rolRepository.save(new Rol(Rol.ANALISTA, "Analista de crédito"));
        Rol aprobador = rolRepository.save(new Rol(Rol.APROBADOR, "Aprobador del comité de crédito"));
        Rol admin = rolRepository.save(new Rol(Rol.ADMIN, "Administrador del sistema"));

        String hash = passwordEncoder.encode(PASSWORD_DEMO);

        usuario("40000001", "Diego", "Ramos Paredes", "analista@demo.com", analista, hash);
        usuario("40000002", "Patricia", "Vega León", "aprobador@demo.com", aprobador, hash);
        usuario("40000003", "Mariana", "Soto Ríos", "admin@demo.com", admin, hash);

        Cliente juan = cliente("12345678", "Juan Carlos", "Pérez Gómez", "cliente@demo.com", "987654321",
                "2500.00", "Asistente administrativo", "Av. Ejemplo 123, Lince, Lima", cliente, hash);
        Cliente maria = cliente("23456789", "María Elena", "López Ruiz", "maria@demo.com", "987111222",
                "1800.00", "Comerciante", "Jr. Ficticio 456, Breña, Lima", cliente, hash);
        Cliente carlos = cliente("34567890", "Carlos Alberto", "Ramírez Soto", "carlos@demo.com", "987333444",
                "3000.00", "Técnico electricista", "Calle Prueba 789, Surquillo, Lima", cliente, hash);
        Cliente ana = cliente("45678901", "Ana Lucía", "Torres Vega", "ana@demo.com", "987555666",
                "4200.00", "Supervisora logística", "Av. Demo 321, San Miguel, Lima", cliente, hash);
        Cliente luis = cliente("56789012", "Luis Miguel", "Quispe Huamán", "luis@demo.com", "987777888",
                "2000.00", "Chofer", "Psje. Muestra 654, Comas, Lima", cliente, hash);

        solicitud(juan, "5000.00", 12, "Educación - estudios de especialización");
        solicitud(maria, "3000.00", 12, "Capital de trabajo para negocio");
        solicitud(carlos, "8000.00", 24, "Consolidación de deudas");
        solicitud(ana, "15000.00", 12, "Mejora del hogar");
        solicitud(luis, "2000.00", 6, "Compra de herramientas de trabajo");

        log.info("Datos de prueba creados. Contraseña de todos los usuarios: {}", PASSWORD_DEMO);
    }

    private Usuario usuario(String dni, String nombres, String apellidos, String email, Rol rol, String hash) {
        Usuario u = new Usuario();
        u.setDni(dni);
        u.setNombres(nombres);
        u.setApellidos(apellidos);
        u.setEmail(email);
        u.setPasswordHash(hash);
        u.setRol(rol);
        u.setActivo(true);
        return usuarioRepository.save(u);
    }

    private Cliente cliente(String dni, String nombres, String apellidos, String email, String celular,
                            String ingreso, String ocupacion, String direccion, Rol rol, String hash) {
        Usuario u = usuario(dni, nombres, apellidos, email, rol, hash);
        Cliente c = new Cliente();
        c.setUsuario(u);
        c.setCelular(celular);
        c.setIngresoMensual(new BigDecimal(ingreso));
        c.setOcupacion(ocupacion);
        c.setDireccion(direccion);
        c.setConsentimientoDatos(true);
        c.setFechaConsentimiento(LocalDateTime.now());
        return clienteRepository.save(c);
    }

    private void solicitud(Cliente c, String monto, int plazo, String motivo) {
        BigDecimal m = new BigDecimal(monto);
        SolicitudPrestamo s = new SolicitudPrestamo();
        s.setCliente(c);
        s.setMonto(m);
        s.setPlazoMeses(plazo);
        s.setMotivo(motivo);
        s.setIngresoDeclarado(c.getIngresoMensual());
        s.setTasaEfectivaAnual(teaBase);
        s.setCuotaEstimada(CalculadoraFinanciera.cuotaFija(m, teaBase, plazo));
        s.setConsentimientoConsulta(true);
        s.setEstado(EstadoSolicitud.PENDIENTE);
        solicitudRepository.save(s);
    }
}
