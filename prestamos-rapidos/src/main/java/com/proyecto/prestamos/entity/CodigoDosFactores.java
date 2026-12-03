package com.proyecto.prestamos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Código de verificación en dos pasos enviado por correo.
 * Nunca se guarda el código: solo su HMAC-SHA256 (codigo_hash). Un usuario tiene como máximo
 * un código vigente; al generar uno nuevo, los anteriores quedan invalidados.
 */
@Entity
@Table(name = "codigos_dos_factores", indexes = @Index(name = "idx_codigo_2fa_usuario", columnList = "id_usuario, fecha_creacion"))
@Getter
@Setter
@NoArgsConstructor
public class CodigoDosFactores {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_codigo")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "codigo_hash", nullable = false, length = 64)
    private String codigoHash;

    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    @Column(nullable = false)
    private int intentos;

    @Column(nullable = false)
    private boolean usado;

    @Column(nullable = false)
    private boolean invalidado;

    /** IP desde la que se pidió (auditoría). */
    @Column(name = "ip_solicitud", length = 45)
    private String ipSolicitud;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_uso")
    private LocalDateTime fechaUso;

    @PrePersist
    void alCrear() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
    }
}
