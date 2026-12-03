package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.EstadoIdentidad;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Cada intento de verificar la identidad de un cliente ante un proveedor autorizado.
 * Por minimización de datos NO se guarda la respuesta del proveedor: solo el resultado,
 * el proveedor, el identificador de la operación y un detalle sin datos personales.
 */
@Entity
@Table(name = "verificaciones_identidad")
@Getter
@Setter
@NoArgsConstructor
public class VerificacionIdentidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_verificacion")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cliente", nullable = false)
    private Cliente cliente;

    @Column(nullable = false, length = 40)
    private String proveedor;

    /** true si el resultado proviene del proveedor de PRUEBAS: no tiene validez. */
    @Column(name = "modo_prueba", nullable = false)
    private boolean modoPrueba;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoIdentidad estado;

    @Column(name = "id_operacion", length = 100)
    private String idOperacion;

    @Column(name = "codigo_resultado", length = 40)
    private String codigoResultado;

    @Column(length = 300)
    private String detalle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_solicitado_por")
    private Usuario solicitadoPor;

    @Column(name = "fecha_consulta", nullable = false)
    private LocalDateTime fechaConsulta;

    @PrePersist
    void alCrear() {
        if (fechaConsulta == null) {
            fechaConsulta = LocalDateTime.now();
        }
    }
}
