package com.proyecto.prestamos.exception;

import org.springframework.http.HttpStatus;

/** 400: datos de entrada que no cumplen las reglas del negocio (RF05). */
public class DatosInvalidosException extends ApiException {

    public DatosInvalidosException(String codigo, String mensaje) {
        super(HttpStatus.BAD_REQUEST, codigo, mensaje);
    }
}
