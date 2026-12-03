package com.proyecto.prestamos.exception;

import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import org.springframework.http.HttpStatus;

/** 409: operación fuera del flujo de estados definido (RF27). */
public class TransicionEstadoInvalidaException extends ApiException {

    public TransicionEstadoInvalidaException(EstadoSolicitud actual, EstadoSolicitud destino) {
        super(HttpStatus.CONFLICT, "TRANSICION_INVALIDA",
                "No se puede pasar la solicitud de " + actual + " a " + destino);
    }

    public TransicionEstadoInvalidaException(String mensaje) {
        super(HttpStatus.CONFLICT, "TRANSICION_INVALIDA", mensaje);
    }
}
