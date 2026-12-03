package com.proyecto.prestamos.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Random;
import java.util.UUID;

/**
 * Actor externo Pasarela de pagos SIMULADA (RF19).
 * No mueve dinero: devuelve una referencia ficticia y un estado.
 * La probabilidad de fallo se configura en app.pasarela.probabilidad-fallo.
 */
@Service
public class PasarelaPagosService {

    public record ResultadoPasarela(boolean exitoso, String referencia, String mensaje) {
    }

    private final Random random = new Random();

    @Value("${app.pasarela.probabilidad-fallo:0.0}")
    private double probabilidadFallo;

    /**
     * Desembolso SIMULADO a una cuenta del Perú. Como una pasarela real, rechaza la operación si la
     * cuenta destino no es un CCI peruano válido o si la moneda no es soles (PEN).
     */
    public ResultadoPasarela procesarDesembolso(BigDecimal monto, String cciDestino, String moneda) {
        if (!com.proyecto.prestamos.util.peru.CciPeru.MONEDA.equals(moneda)) {
            return new ResultadoPasarela(false, "DES-RECHAZADO", "MONEDA_NO_PERMITIDA: solo se desembolsa en soles (PEN)");
        }
        var error = com.proyecto.prestamos.util.peru.CciPeru.error(cciDestino);
        if (error.isPresent()) {
            return new ResultadoPasarela(false, "DES-RECHAZADO", "CCI_INVALIDO: " + error.get());
        }
        return procesar("DES", monto);
    }

    public ResultadoPasarela procesarCobro(BigDecimal monto) {
        return procesar("PAS", monto);
    }

    private ResultadoPasarela procesar(String prefijo, BigDecimal monto) {
        String referencia = prefijo + "-FAKE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        boolean exitoso = random.nextDouble() >= probabilidadFallo;
        String mensaje = exitoso
                ? "Operación simulada exitosa por S/ " + monto
                : "La pasarela simulada rechazó la operación (PASARELA_FALLIDA)";
        return new ResultadoPasarela(exitoso, referencia, mensaje);
    }
}
