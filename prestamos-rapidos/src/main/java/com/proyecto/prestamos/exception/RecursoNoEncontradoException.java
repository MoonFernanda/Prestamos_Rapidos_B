package com.proyecto.prestamos.exception;

import org.springframework.http.HttpStatus;

/** 404: DNI no encontrado, solicitud inexistente, reporte SBS/Buró inexistente, etc. */
public class RecursoNoEncontradoException extends ApiException {

    public RecursoNoEncontradoException(String codigo, String mensaje) {
        super(HttpStatus.NOT_FOUND, codigo, mensaje);
    }
}
