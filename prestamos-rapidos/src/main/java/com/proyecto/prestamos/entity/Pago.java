package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.EstadoPago;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Pago de una cuota vía pasarela SIMULADA (RF19, RF21).
 * Se registran también los intentos fallidos (RNF13).
 */
@Entity
@Table(name = "pagos")
@Getter
@Setter
@NoArgsConstructor
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cuota", nullable = false)
    private Cuota cuota;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoPago estado;

    @Column(name = "referencia_externa", nullable = false, unique = true, length = 60)
    private String referenciaExterna;

    @Column(name = "medio_pago", length = 30)
    private String medioPago;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_registrado_por")
    private Usuario registradoPor;

    @Column(name = "fecha_pago", nullable = false)
    private LocalDateTime fechaPago;

    @PrePersist
    void alCrear() {
        if (fechaPago == null) {
            fechaPago = LocalDateTime.now();
        }
    }
}
