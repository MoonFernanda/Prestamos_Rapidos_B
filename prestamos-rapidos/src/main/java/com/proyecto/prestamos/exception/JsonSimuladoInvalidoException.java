package com.proyecto.prestamos.exception;

import org.springframework.http.HttpStatus;

/** 502: el JSON simulado del Buró o de la SBS no se pudo leer (RF26). */
public class JsonSimuladoInvalidoException extends ApiException {

    public JsonSimuladoInvalidoException(String codigo, String mensaje) {
        super(HttpStatus.BAD_GATEWAY, codigo, mensaje);
    }
}
