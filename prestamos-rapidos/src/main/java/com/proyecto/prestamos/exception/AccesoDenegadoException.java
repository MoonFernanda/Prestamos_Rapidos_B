package com.proyecto.prestamos.exception;

import org.springframework.http.HttpStatus;

/** 403: el usuario está autenticado pero no puede ver/modificar ese recurso. */
public class AccesoDenegadoException extends ApiException {

    public AccesoDenegadoException(String mensaje) {
        super(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", mensaje);
    }
}
