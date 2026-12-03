package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.GananciaMesDto;
import com.proyecto.prestamos.dto.GananciasDto;
import com.proyecto.prestamos.entity.Cuota;
import com.proyecto.prestamos.entity.Prestamo;
import com.proyecto.prestamos.entity.enums.EstadoCuota;
import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import com.proyecto.prestamos.repository.PrestamoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.TreeMap;

/** Ganancias del negocio (RF de gerencia): intereses cobrados, por cobrar y proyectados de los préstamos desembolsados. */
@Service
@RequiredArgsConstructor
public class GananciasService {

    private final PrestamoRepository prestamoRepository;

    /** Préstamos desembolsados entre {@code desde} y {@code hasta} (ambos opcionales, inclusive). */
    @Transactional(readOnly = true)
    public GananciasDto calcular(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new DatosInvalidosException("RANGO_INVALIDO", "La fecha 'desde' no puede ser posterior a 'hasta'");
        }
        LocalDate hoy = LocalDate.now();
        BigDecimal capital = BigDecimal.ZERO, capitalRec = BigDecimal.ZERO;
        BigDecimal cobrados = BigDecimal.ZERO, porCobrar = BigDecimal.ZERO, vencidos = BigDecimal.ZERO;
        int n = 0;
        Map<YearMonth, BigDecimal[]> meses = new TreeMap<>();   // [cobrado, programado]

        for (Prestamo p : prestamoRepository.findAllByOrderByFechaCreacionDesc()) {
            if (p.getEstado() != EstadoPrestamo.VIGENTE && p.getEstado() != EstadoPrestamo.CANCELADO) {
                continue;                                         // solo lo realmente desembolsado
            }
            LocalDate fd = p.getFechaDesembolso() == null ? null : p.getFechaDesembolso().toLocalDate();
            if (fd == null || (desde != null && fd.isBefore(desde)) || (hasta != null && fd.isAfter(hasta))) {
                continue;
            }
            n++;
            capital = capital.add(p.getMontoAprobado());
            for (Cuota c : p.getCuotas()) {
                BigDecimal[] fila = meses.computeIfAbsent(YearMonth.from(c.getFechaVencimiento()),
                        k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                fila[1] = fila[1].add(c.getMontoInteres());
                if (c.getEstado() == EstadoCuota.PAGADA) {
                    cobrados = cobrados.add(c.getMontoInteres());
                    capitalRec = capitalRec.add(c.getMontoCapital());
                    YearMonth mesPago = YearMonth.from(c.getFechaPago() != null ? c.getFechaPago().toLocalDate() : c.getFechaVencimiento());
                    BigDecimal[] fp = meses.computeIfAbsent(mesPago, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                    fp[0] = fp[0].add(c.getMontoInteres());
                } else if (c.getEstado() == EstadoCuota.VENCIDA || c.getFechaVencimiento().isBefore(hoy)) {
                    vencidos = vencidos.add(c.getMontoInteres());
                } else {
                    porCobrar = porCobrar.add(c.getMontoInteres());
                }
            }
        }
        BigDecimal proyectada = cobrados.add(porCobrar).add(vencidos);
        var porMes = meses.entrySet().stream()
                .map(e -> new GananciaMesDto(e.getKey().toString(), e.getValue()[0].setScale(2, RoundingMode.HALF_UP),
                        e.getValue()[1].setScale(2, RoundingMode.HALF_UP))).toList();
        return new GananciasDto(n, dos(capital), dos(capitalRec), dos(capital.subtract(capitalRec)), dos(cobrados),
                dos(porCobrar), dos(vencidos), dos(proyectada), porcentaje(proyectada, capital),
                porcentaje(capitalRec, capital), porMes);
    }

    private static BigDecimal dos(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        return total.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                : parte.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP);
    }
}
