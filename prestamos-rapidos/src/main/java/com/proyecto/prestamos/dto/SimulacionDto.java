package com.proyecto.prestamos.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * cuotaMaximaPermitida / dentroDelLimite: la cuota mensual no puede exceder una fracción del ingreso
 * declarado (1/3 por defecto, configurable hasta 1/2 en app.prestamo.cuota-max-fraccion-ingreso).
 */
public record SimulacionDto(BigDecimal monto, int plazoMeses, BigDecimal tea, BigDecimal cuota,
                            BigDecimal totalIntereses, BigDecimal totalPagar,
                            BigDecimal cuotaMaximaPermitida, boolean dentroDelLimite, String aviso,
                            List<CuotaSimuladaDto> cronograma) {
}
