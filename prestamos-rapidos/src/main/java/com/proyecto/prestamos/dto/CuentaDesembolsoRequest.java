package com.proyecto.prestamos.dto;

import com.proyecto.prestamos.validacion.anotaciones.CciPeru;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

/** Cuenta peruana en soles donde la pasarela abonará el préstamo. */
public record CuentaDesembolsoRequest(
        @NotBlank(message = "Ingrese el CCI de su cuenta") @CciPeru String cci,
        @AssertTrue(message = "Debe declarar que la cuenta está a su nombre y es en soles") boolean declaraTitularidad) {
}
