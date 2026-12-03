package com.proyecto.prestamos.exception;

import org.springframework.http.HttpStatus;

/** 409: duplicados (DNI/correo), cuota ya pagada, etc. */
public class ConflictoException extends ApiException {

    public ConflictoException(String codigo, String mensaje) {
        super(HttpStatus.CONFLICT, codigo, mensaje);
    }
}
