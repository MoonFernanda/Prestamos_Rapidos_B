package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Préstamo creado a partir de una solicitud APROBADA (RF18).
 * Al desembolsarse (pasarela simulada) genera su cronograma de cuotas (RF20).
 */
@Entity
@Table(name = "prestamos")
@Getter
@Setter
@NoArgsConstructor
public class Prestamo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_prestamo")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false, unique = true)
    private SolicitudPrestamo solicitud;

    @Column(name = "monto_aprobado", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoAprobado;

    @Column(name = "tasa_efectiva_anual", nullable = false, precision = 5, scale = 2)
    private BigDecimal tasaEfectivaAnual;

    @Column(name = "plazo_meses", nullable = false)
    private Integer plazoMeses;

    @Column(name = "cuota_mensual", nullable = false, precision = 12, scale = 2)
    private BigDecimal cuotaMensual;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private EstadoPrestamo estado = EstadoPrestamo.PENDIENTE_DESEMBOLSO;

    /** Referencia devuelta por la pasarela de pagos simulada (RF19). */
    @Column(name = "referencia_desembolso", length = 60)
    private String referenciaDesembolso;

    @Column(name = "fecha_desembolso")
    private LocalDateTime fechaDesembolso;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @OneToMany(mappedBy = "prestamo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero ASC")
    private List<Cuota> cuotas = new ArrayList<>();

    @PrePersist
    void alCrear() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
    }

    public void agregarCuota(Cuota cuota) {
        cuota.setPrestamo(this);
        cuotas.add(cuota);
    }
}
