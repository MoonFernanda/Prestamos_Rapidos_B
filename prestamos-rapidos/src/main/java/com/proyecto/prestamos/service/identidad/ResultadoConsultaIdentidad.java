package com.proyecto.prestamos.service.identidad;

/**
 * Respuesta normalizada de un proveedor de identidad.
 * Los nombres y el dígito verificador solo se usan en memoria para compararlos; no se guardan.
 */
public record ResultadoConsultaIdentidad(Tipo tipo, String nombres, String apellidoPaterno,
                                         String apellidoMaterno, String digitoVerificador,
                                         String idOperacion, String codigo, String mensaje) {

    public enum Tipo {
        ENCONTRADO,
        NO_ENCONTRADO,
        NO_CONFIGURADO,
        ERROR
    }

    public static ResultadoConsultaIdentidad encontrado(String nombres, String paterno, String materno, String idOperacion) {
        return encontrado(nombres, paterno, materno, null, idOperacion);
    }

    public static ResultadoConsultaIdentidad encontrado(String nombres, String paterno, String materno,
                                                        String digitoVerificador, String idOperacion) {
        return new ResultadoConsultaIdentidad(Tipo.ENCONTRADO, nombres, paterno, materno, digitoVerificador,
                idOperacion, "OK", null);
    }

    public static ResultadoConsultaIdentidad noEncontrado(String idOperacion) {
        return new ResultadoConsultaIdentidad(Tipo.NO_ENCONTRADO, null, null, null, null, idOperacion,
                "DNI_NO_ENCONTRADO", "El proveedor no encontró el DNI");
    }

    public static ResultadoConsultaIdentidad noConfigurado(String mensaje) {
        return new ResultadoConsultaIdentidad(Tipo.NO_CONFIGURADO, null, null, null, null, null,
                "PROVEEDOR_NO_CONFIGURADO", mensaje);
    }

    public static ResultadoConsultaIdentidad error(String codigo, String mensaje) {
        return new ResultadoConsultaIdentidad(Tipo.ERROR, null, null, null, null, null, codigo, mensaje);
    }
}
