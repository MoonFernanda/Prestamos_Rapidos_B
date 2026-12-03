package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.CalificacionSbs;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Reporte SBS SIMULADO asociado a una solicitud (RF07, RF09).
 * Se guarda también el JSON leído, para poder reconstruir la evaluación.
 */
@Entity
@Table(name = "reportes_sbs")
@Getter
@Setter
@NoArgsConstructor
public class ReporteSbs {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_reporte_sbs")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudPrestamo solicitud;

    @Column(nullable = false, length = 8)
    private String dni;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private CalificacionSbs calificacion;

    @Column(name = "deuda_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal deudaTotal;

    @Column(name = "creditos_activos", nullable = false)
    private Integer creditosActivos;

    @Column(name = "dias_atraso", nullable = false)
    private Integer diasAtraso;

    @Column(name = "numero_entidades", nullable = false)
    private Integer numeroEntidades;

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
