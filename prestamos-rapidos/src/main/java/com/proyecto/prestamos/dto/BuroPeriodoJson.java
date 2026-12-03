package com.proyecto.prestamos.dto;

import java.math.BigDecimal;

public record BuroPeriodoJson(String periodo, String semaforo, BigDecimal deuda) {
}
