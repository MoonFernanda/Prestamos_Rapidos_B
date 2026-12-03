package com.proyecto.prestamos.dto;

import jakarta.validation.constraints.Size;

/** Medio de pago simulado, ej. "Visa •••• 8192" (opcional). */
public record PagoRequest(@Size(max = 30) String medioPago) {
}
