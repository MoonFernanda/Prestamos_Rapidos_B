package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.TipoDecision;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Decisión del aprobador del comité de crédito (RF16, RF17). */
@Entity
@Table(name = "decisiones_comite")
@Getter
@Setter
@NoArgsConstructor
public class DecisionComite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_decision")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudPrestamo solicitud;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_aprobador", nullable = false)
    private Usuario aprobador;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoDecision decision;

    @Column(nullable = false, length = 1000)
    private String justificacion;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @PrePersist
    void alCrear() {
        if (fecha == null) {
            fecha = LocalDateTime.now();
        }
    }
}
