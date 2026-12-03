package com.proyecto.prestamos.dto;

import java.math.BigDecimal;

public record SbsDeudaJson(String entidad, String calificacion, BigDecimal saldoDeuda, Integer diasVencidos) {
}
