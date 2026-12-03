package com.proyecto.prestamos.exception;

import org.springframework.http.HttpStatus;

/**
 * Excepción base del negocio. Cada una lleva su código HTTP y un código
 * de error estable que el frontend puede interpretar (RNF12).
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;

    public ApiException(HttpStatus status, String codigo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }
}
