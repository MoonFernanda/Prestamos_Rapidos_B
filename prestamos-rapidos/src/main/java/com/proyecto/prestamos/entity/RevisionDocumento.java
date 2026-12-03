package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Historial de revisiones de un documento: cada cambio de estado con su responsable,
 * su motivo y las alertas que el sistema detectó en ese momento.
 * revisor es null cuando el cambio lo origina el cliente (carga o reemplazo del archivo).
 */
@Entity
@Table(name = "revisiones_documento")
@Getter
@Setter
@NoArgsConstructor
public class RevisionDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_revision")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_documento", nullable = false)
    private DocumentoSolicitud documento;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_anterior", length = 25)
    private EstadoDocumento estadoAnterior;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_nuevo", nullable = false, length = 25)
    private EstadoDocumento estadoNuevo;

    @Column(length = 500)
    private String motivo;

    /** Alertas automáticas (vigencia, dirección, titular, monto) en el momento de la revisión. */
    @Column(length = 1000)
    private String alertas;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_revisor")
    private Usuario revisor;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @PrePersist
    void alCrear() {
        if (fecha == null) {
            fecha = LocalDateTime.now();
        }
    }
}
