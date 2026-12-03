package com.proyecto.prestamos.service.identidad;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Proveedor por defecto: no hay convenio ni credenciales. No consulta nada y la identidad
 * queda PENDIENTE (nunca se marca como verificada sin una fuente autorizada).
 */
@Component
@ConditionalOnProperty(name = "app.identidad.proveedor", havingValue = "ninguno", matchIfMissing = true)
public class ProveedorIdentidadNoConfigurado implements ProveedorIdentidad {

    @Override
    public String nombre() {
        return "NO_CONFIGURADO";
    }

    @Override
    public boolean esModoPrueba() {
        return false;
    }

    @Override
    public boolean disponible() {
        return false;
    }

    @Override
    public ResultadoConsultaIdentidad consultar(String dni) {
        return ResultadoConsultaIdentidad.noConfigurado(
                "No hay un proveedor autorizado de identidad configurado; la verificación queda pendiente");
    }
}
