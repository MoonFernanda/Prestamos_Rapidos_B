package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.EstadoCuota;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Cuota del cronograma (RF20). N° de cuotas = plazo en meses. */
@Entity
@Table(name = "cuotas",
       uniqueConstraints = @UniqueConstraint(name = "uk_cuota_prestamo_numero",
                                             columnNames = {"id_prestamo", "numero"}))
@Getter
@Setter
@NoArgsConstructor
public class Cuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cuota")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_prestamo", nullable = false)
    private Prestamo prestamo;

    @Column(nullable = false)
    private Integer numero;

    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate fechaVencimiento;

    @Column(name = "monto_capital", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoCapital;

    @Column(name = "monto_interes", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoInteres;

    @Column(name = "monto_cuota", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoCuota;

    /** Saldo de capital después de pagar esta cuota. */
    @Column(name = "saldo_capital", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoCapital;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoCuota estado = EstadoCuota.PENDIENTE;

    @Column(name = "fecha_pago")
    private LocalDateTime fechaPago;
}
