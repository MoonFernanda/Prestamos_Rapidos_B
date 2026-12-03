package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.NivelRiesgo;
import com.proyecto.prestamos.entity.enums.ResultadoEvaluacion;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Resultado del motor de riesgo académico (RF10, RF11).
 * detalleReglas guarda en JSON cada regla evaluada, su valor y si se cumplió,
 * para que el analista vea POR QUÉ el resultado es APTO / NO APTO.
 */
@Entity
@Table(name = "evaluaciones_riesgo")
@Getter
@Setter
@NoArgsConstructor
public class EvaluacionRiesgo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_evaluacion")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudPrestamo solicitud;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_reporte_sbs")
    private ReporteSbs reporteSbs;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_reporte_buro")
    private ReporteBuro reporteBuro;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_riesgo", nullable = false, length = 15)
    private NivelRiesgo nivelRiesgo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ResultadoEvaluacion resultado;

    /** Puntaje de riesgo 0 - 100 (más alto = más riesgo). */
    @Column(nullable = false)
    private Integer puntaje;

    @Column(name = "cuota_estimada", nullable = false, precision = 12, scale = 2)
    private BigDecimal cuotaEstimada;

    @Column(name = "capacidad_pago", nullable = false, precision = 12, scale = 2)
    private BigDecimal capacidadPago;

    /** Porcentaje, ej. 24.00 = 24 %. */
    @Column(name = "ratio_cuota_ingreso", nullable = false, precision = 7, scale = 2)
    private BigDecimal ratioCuotaIngreso;

    @Column(name = "detalle_reglas", columnDefinition = "TEXT", nullable = false)
    private String detalleReglas;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_evaluado_por")
    private Usuario evaluadoPor;

    @Column(name = "fecha_evaluacion", nullable = false)
    private LocalDateTime fechaEvaluacion;

    @PrePersist
    void alCrear() {
        if (fechaEvaluacion == null) {
            fechaEvaluacion = LocalDateTime.now();
        }
    }
}
