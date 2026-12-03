package com.proyecto.prestamos.config;

import com.proyecto.prestamos.service.identidad.ProveedorIdentidad;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Al arrancar, informa qué proveedor de identidad quedó activo (nunca imprime el token). */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class IdentidadInicioLogger implements CommandLineRunner {

    private final ProveedorIdentidad proveedor;

    @Override
    public void run(String... args) {
        if (proveedor.disponible()) {
            log.info("Verificación de identidad: {} (oficial: {}, prueba: {})", proveedor.nombre(),
                    proveedor.esFuenteOficial(), proveedor.esModoPrueba());
            return;
        }
        log.warn("""

                ============================================================================
                 VERIFICACIÓN DE IDENTIDAD NO CONFIGURADA: las identidades quedarán PENDIENTES.
                 Proveedor activo: {}
                 Defina app.identidad.proveedor (miapi | factiliza | apiperu | reniec) y su token en:
                   1) src/main/resources/secretos-locales.properties  (recomendado), o
                   2) ./config/application.properties (relativo a la carpeta de trabajo), o
                   3) variables de entorno IDENTIDAD_PROVEEDOR y MIAPI_TOKEN / FACTILIZA_TOKEN / APIPERU_TOKEN.
                 Carpeta de trabajo actual: {}
                ============================================================================""",
                proveedor.nombre(), System.getProperty("user.dir"));
    }
}
