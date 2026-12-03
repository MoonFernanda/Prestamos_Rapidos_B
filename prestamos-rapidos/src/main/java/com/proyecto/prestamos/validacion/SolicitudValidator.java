package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.dto.SolicitudRequest;
import com.proyecto.prestamos.service.PoliticaCredito;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

import java.math.BigDecimal;

/**
 * Reglas de negocio de la solicitud que relacionan VARIOS campos (operación CREATE):
 * rango del producto, TOPE según el sueldo mensual y plazo máximo para montos menores.
 */
@Component
public class SolicitudValidator implements Validator {

    private final PoliticaCredito politica;
    private final BigDecimal montoMenor;
    private final int plazoMaximoMontoMenor;

    public SolicitudValidator(PoliticaCredito politica,
                              @Value("${app.prestamo.monto-menor}") BigDecimal montoMenor,
                              @Value("${app.prestamo.plazo-maximo-monto-menor}") int plazoMaximoMontoMenor) {
        this.politica = politica;
        this.montoMenor = montoMenor;
        this.plazoMaximoMontoMenor = plazoMaximoMontoMenor;
    }

    @Override
    public boolean supports(Class<?> clazz) {
        return SolicitudRequest.class.equals(clazz);
    }

    @Override
    public void validate(Object target, Errors errors) {
        SolicitudRequest s = (SolicitudRequest) target;
        BigDecimal monto = s.monto();
        if (monto != null) {
            if (monto.compareTo(politica.getMontoMinimo()) < 0 || monto.compareTo(politica.getMontoMaximo()) > 0) {
                Rechazos.campo(errors, "monto", monto, "solicitud.monto.rango", "El monto debe estar entre S/ "
                        + politica.getMontoMinimo() + " y S/ " + politica.getMontoMaximo());
            }
            if (s.ingresoMensual() != null && s.ingresoMensual().signum() > 0) {
                var tipo = s.tipoEfectivo();
                BigDecimal reconocido = politica.ingresoReconocido(s.ingresoMensual(), tipo);
                BigDecimal tope = politica.topePara(reconocido, s.valorAval());
                if (monto.compareTo(tope) > 0) {
                    String base = tipo.esFormal() ? "Con un sueldo mensual de S/ " + s.ingresoMensual()
                            : "Con un ingreso reconocido de S/ " + reconocido + " (" + tipo.getDescripcion().toLowerCase()
                            + ": " + tipo.getFactor().multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString() + "% de lo declarado)";
                    Rechazos.campo(errors, "monto", monto, "solicitud.monto.superaTope",
                            base + " puede solicitar hasta S/ " + tope
                                    + (s.valorAval().signum() > 0 ? " (considerando el aval de productos)" : ""));
                }
            }
            if (s.tipoEfectivo() == com.proyecto.prestamos.entity.enums.TipoIngreso.EMPRENDEDOR
                    && s.valorAval().signum() <= 0) {
                Rechazos.campo(errors, "avalProductos", null, "solicitud.aval.requerido",
                        "Los emprendedores deben indicar al menos un producto que venden como aval");
            }
            if (s.tipoEfectivo() != com.proyecto.prestamos.entity.enums.TipoIngreso.EMPRENDEDOR
                    && s.avalProductos() != null && !s.avalProductos().isEmpty()) {
                Rechazos.campo(errors, "avalProductos", null, "solicitud.aval.noAplica",
                        "El aval de productos solo aplica a emprendedores");
            }
            if (s.plazoMeses() != null && monto.compareTo(montoMenor) < 0 && s.plazoMeses() > plazoMaximoMontoMenor) {
                Rechazos.campo(errors, "plazoMeses", s.plazoMeses(), "solicitud.plazo.montoMenor",
                        "Para montos menores a S/ " + montoMenor + " el plazo máximo es de "
                                + plazoMaximoMontoMenor + " meses");
            }
        }
        if (s.motivo() != null && !s.motivo().isBlank() && s.motivo().trim().length() < 5) {
            Rechazos.campo(errors, "motivo", s.motivo(), "solicitud.motivo.corto",
                    "Describa el motivo con al menos 5 caracteres");
        }
    }
}
