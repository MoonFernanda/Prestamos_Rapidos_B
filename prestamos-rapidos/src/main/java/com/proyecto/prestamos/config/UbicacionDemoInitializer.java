package com.proyecto.prestamos.config;

import com.proyecto.prestamos.entity.VerificacionIdentidad;
import com.proyecto.prestamos.entity.enums.EstadoIdentidad;
import com.proyecto.prestamos.repository.VerificacionIdentidadRepository;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Entorno académico: las cuentas de prueba (@demo.com) creadas antes de exigir ubicación, cuenta e identidad
 * reciben Lima / Lima / distrito y un CCI FICTICIO con formato válido (entidad 002), para poder probar
 * el desembolso. Las cuentas reales deben registrar sus propios datos.
 */
@Slf4j
@Component
@Order(3)
@RequiredArgsConstructor
public class UbicacionDemoInitializer implements CommandLineRunner {

    private final ClienteRepository clienteRepository;
    private final VerificacionIdentidadRepository verificacionRepository;

    @Override
    @Transactional
    public void run(String... args) {
        int n = 0;
        for (Cliente c : clienteRepository.findAll()) {
            String email = c.getUsuario().getEmail();
            if (!email.toLowerCase().endsWith("@demo.com")) {
                continue;
            }
            if (c.getDepartamento() == null) {
                c.setDepartamento("Lima");
                c.setProvincia("Lima");
                c.setDistrito(distritoDe(c.getDireccion()));
                n++;
            }
            if (verificacionRepository.findFirstByClienteIdOrderByFechaConsultaDesc(c.getId()).isEmpty()) {
                // Sin consultar a nadie: queda marcada como PRUEBA y así la ve el cliente y el analista
                VerificacionIdentidad v = new VerificacionIdentidad();
                v.setCliente(c);
                v.setProveedor("PRUEBAS (datos ficticios)");
                v.setModoPrueba(true);
                v.setEstado(EstadoIdentidad.VERIFICADO);
                v.setIdOperacion("DEMO-" + c.getId());
                v.setCodigoResultado("DEMO_PRECARGADO");
                v.setDetalle("Cuenta de demostración: identidad precargada, no se consultó a ningún proveedor");
                verificacionRepository.save(v);
            }
            if (c.getCciDesembolso() == null) {
                // 002 (entidad del catálogo BCRP) + oficina 191 + cuenta de 12 dígitos derivada del DNI + 2 de control (ficticios)
                c.setCciDesembolso("002191" + String.format("%012d", Long.parseLong(c.getUsuario().getDni())) + "00");
                c.setFechaRegistroCuenta(LocalDateTime.now());
            }
        }
        if (n > 0) {
            log.info("Ubicación y cuenta de demostración asignadas a {} cliente(s) @demo.com", n);
        }
    }

    /** "Av. Ejemplo 123, Lince, Lima" -> "Lince"; si no se puede deducir, "Cercado de Lima". */
    static String distritoDe(String direccion) {
        if (direccion != null && direccion.contains(",")) {
            java.util.List<String> partes = new java.util.ArrayList<>(java.util.Arrays.stream(direccion.split(","))
                    .map(String::trim).toList());
            // Quita al final "Lima", "Perú" (departamento/país), que no son el distrito
            while (partes.size() > 1 && partes.get(partes.size() - 1).toLowerCase().matches("lima|per[uú]")) {
                partes.remove(partes.size() - 1);
            }
            if (partes.size() > 1 && partes.get(partes.size() - 1).matches("[\\p{L} .'-]{2,60}")) {
                return partes.get(partes.size() - 1);
            }
        }
        return "Cercado de Lima";
    }
}
