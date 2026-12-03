package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.dto.FiltroSolicitudes;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Coherencia entre filtros (operación READ): rangos de fechas y de montos. */
@Component
public class FiltroSolicitudesValidator implements Validator {

    static final int MAX_DIAS_RANGO = 366;

    @Override
    public boolean supports(Class<?> clazz) {
        return FiltroSolicitudes.class.equals(clazz);
    }

    @Override
    public void validate(Object target, Errors errors) {
        FiltroSolicitudes f = (FiltroSolicitudes) target;
        if (f.getDesde() != null && f.getHasta() != null) {
            if (f.getDesde().isAfter(f.getHasta())) {
                Rechazos.campo(errors, "desde", f.getDesde(), "filtro.fechas.orden",
                        "La fecha 'desde' no puede ser posterior a 'hasta'");
            } else if (ChronoUnit.DAYS.between(f.getDesde(), f.getHasta()) > MAX_DIAS_RANGO) {
                Rechazos.campo(errors, "hasta", f.getHasta(), "filtro.fechas.rango",
                        "El rango de fechas no puede superar un año");
            }
        }
        if (f.getDesde() != null && f.getDesde().isAfter(LocalDate.now())) {
            Rechazos.campo(errors, "desde", f.getDesde(), "filtro.fechas.futura", "La fecha 'desde' no puede ser futura");
        }
        if (f.getMontoMin() != null && f.getMontoMax() != null && f.getMontoMin().compareTo(f.getMontoMax()) > 0) {
            Rechazos.campo(errors, "montoMin", f.getMontoMin(), "filtro.montos.orden",
                    "El monto mínimo no puede ser mayor que el máximo");
        }
    }
}
