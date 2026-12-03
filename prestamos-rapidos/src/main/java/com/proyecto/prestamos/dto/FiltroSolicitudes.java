package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Filtros del listado de solicitudes (GET /api/solicitudes?...). Se enlaza con @ModelAttribute,
 * se valida con anotaciones (cada campo) y con FiltroSolicitudesValidator (campos relacionados).
 * Todos son opcionales.
 */
@Getter
@Setter
public class FiltroSolicitudes {

    /** Uno o varios estados: ?estado=PENDIENTE&estado=OBSERVADA */
    private List<EstadoSolicitud> estado;

    /** DNI completo o sus primeros dígitos. */
    @Pattern(regexp = "\\d{1,8}", message = "El DNI solo puede contener entre 1 y 8 dígitos")
    private String dni;

    /** Busca en el código (SOL-...) o en el nombre del cliente. */
    @Size(max = 60, message = "El texto de búsqueda admite máximo 60 caracteres")
    private String texto;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate desde;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hasta;

    @DecimalMin(value = "0", message = "El monto mínimo no puede ser negativo")
    private BigDecimal montoMin;

    @DecimalMin(value = "0", message = "El monto máximo no puede ser negativo")
    private BigDecimal montoMax;

    @Pattern(regexp = "RIESGO_BAJO|RIESGO_MEDIO|RIESGO_ALTO|SIN_EVALUAR",
            message = "Nivel de riesgo no válido")
    private String riesgo;
}
