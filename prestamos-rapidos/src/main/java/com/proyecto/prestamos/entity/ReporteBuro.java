package com.proyecto.prestamos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Reporte del Buró de crédito SIMULADO asociado a una solicitud (RF08, RF09).
 */
@Entity
@Table(name = "reportes_buro")
@Getter
@Setter
@NoArgsConstructor
public class ReporteBuro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_reporte_buro")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudPrestamo solicitud;

    @Column(nullable = false, length = 8)
    private String dni;

    /** Score 0 - 1000. */
    @Column(nullable = false)
    private Integer score;

    @Column(name = "nivel_score", length = 40)
    private String nivelScore;

    /** Semáforo del último periodo: V (verde), A (amarillo), R (rojo), G (sin info). */
    @Column(name = "semaforo_actual", length = 1)
    private String semaforoActual;

    @Column(name = "deuda_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal deudaTotal;

    @Column(name = "deuda_impaga", nullable = false, precision = 12, scale = 2)
    private BigDecimal deudaImpaga;

    @Column(name = "creditos_activos", nullable = false)
    private Integer creditosActivos;

    @Column(name = "dias_atraso", nullable = false)
    private Integer diasAtraso;

    @Column(name = "json_origen", columnDefinition = "TEXT")
    private String jsonOrigen;

    @Column(nullable = false)
    private boolean simulado = true;

    @Column(name = "fecha_consulta", nullable = false)
    private LocalDateTime fechaConsulta;

    @PrePersist
    void alCrear() {
        if (fechaConsulta == null) {
            fechaConsulta = LocalDateTime.now();
        }
    }
}
