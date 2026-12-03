package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.dto.DatosDocumentoRequest;
import com.proyecto.prestamos.dto.VerificacionDocumentoRequest;
import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

import java.time.YearMonth;

/**
 * Reglas cruzadas de la revisión de documentos y de los datos declarados del documento.
 * Ejemplo de validación de una relación: el documento (hijo) debe ser coherente con su estado.
 */
@Component
public class VerificacionDocumentoValidator implements Validator {

    @Override
    public boolean supports(Class<?> clazz) {
        return VerificacionDocumentoRequest.class.equals(clazz) || DatosDocumentoRequest.class.equals(clazz);
    }

    @Override
    public void validate(Object target, Errors errors) {
        if (target instanceof DatosDocumentoRequest datos) {
            validarDatos(errors, "", datos);
            return;
        }
        VerificacionDocumentoRequest r = (VerificacionDocumentoRequest) target;
        String obs = r.observacion() == null ? "" : r.observacion().trim();
        if ((r.estado() == EstadoDocumento.RECHAZADO || r.estado() == EstadoDocumento.REQUIERE_INFORMACION)
                && obs.length() < 10) {
            Rechazos.campo(errors, "observacion", r.observacion(), "documento.observacion.requerida",
                    "Indique el motivo (mínimo 10 caracteres) para que el cliente pueda corregirlo");
        }
        if (r.estado() == EstadoDocumento.PENDIENTE) {
            Rechazos.campo(errors, "estado", r.estado(), "documento.estado.invalido",
                    "El resultado debe ser VALIDADO, RECHAZADO o REQUIERE_INFORMACION");
        }
        if (r.datos() != null) {
            validarDatos(errors, "datos.", r.datos());
        }
    }

    static void validarDatos(Errors errors, String prefijo, DatosDocumentoRequest d) {
        if (Boolean.FALSE.equals(d.titularEsCliente())
                && (d.parentescoTitular() == null || d.parentescoTitular().isBlank())) {
            Rechazos.campo(errors, prefijo + "parentescoTitular", null, "documento.parentesco.requerido",
                    "Si el recibo está a nombre de otra persona, indique el parentesco o relación");
        }
        if (d.periodo() != null && d.periodo().matches("\\d{4}-(0[1-9]|1[0-2])")
                && YearMonth.parse(d.periodo()).isAfter(YearMonth.now())) {
            Rechazos.campo(errors, prefijo + "periodo", d.periodo(), "documento.periodo.futuro",
                    "El periodo de la boleta no puede ser futuro");
        }
    }
}
