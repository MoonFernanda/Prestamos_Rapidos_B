package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.Recomendacion;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Observaciones y recomendación del analista de crédito (RF13, RF14). */
@Entity
@Table(name = "analisis")
@Getter
@Setter
@NoArgsConstructor
public class Analisis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_analisis")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudPrestamo solicitud;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_analista", nullable = false)
    private Usuario analista;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Recomendacion recomendacion;

    @Column(nullable = false, length = 1000)
    private String observaciones;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @PrePersist
    void alCrear() {
        if (fecha == null) {
            fecha = LocalDateTime.now();
        }
    }
}
