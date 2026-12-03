package com.proyecto.prestamos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Registro de auditoría (RF25, RNF09). Solo se inserta, nunca se edita.
 * Se guarda el correo del usuario como texto para que el registro
 * sobreviva aunque el usuario se desactive.
 */
@Entity
@Table(name = "auditoria", indexes = {
        @Index(name = "idx_auditoria_fecha", columnList = "fecha"),
        @Index(name = "idx_auditoria_usuario", columnList = "usuario")
})
@Getter
@Setter
@NoArgsConstructor
public class Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_auditoria")
    private Long id;

    @Column(nullable = false, length = 120, updatable = false)
    private String usuario;

    /** Ej.: LOGIN, CONSULTA_CLIENTE, CONSULTA_SBS, EVALUACION_RIESGO, APROBACION. */
    @Column(nullable = false, length = 40, updatable = false)
    private String accion;

    @Column(length = 40, updatable = false)
    private String entidad;

    @Column(name = "entidad_id", updatable = false)
    private Long entidadId;

    @Column(nullable = false, length = 500, updatable = false)
    private String descripcion;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fecha;

    @PrePersist
    void alCrear() {
        if (fecha == null) {
            fecha = LocalDateTime.now();
        }
    }
}
