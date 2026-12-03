package com.proyecto.prestamos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Perfil del cliente. Los datos de identidad (DNI, nombres, correo)
 * viven en Usuario; aquí van los datos propios del solicitante.
 */
@Entity
@Table(name = "clientes")
@Getter
@Setter
@NoArgsConstructor
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cliente")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false, unique = true)
    private Usuario usuario;

    @Column(nullable = false, length = 9)
    private String celular;

    @Column(length = 200)
    private String direccion;

    @Column(length = 100)
    private String ocupacion;

    // ---------- Ubicación en el Perú (validada al desembolsar) ----------
    @Column(length = 40)
    private String departamento;

    @Column(length = 60)
    private String provincia;

    @Column(length = 60)
    private String distrito;

    // ---------- Cuenta para el desembolso (pasarela de pagos) ----------
    /** CCI de 20 dígitos de una entidad peruana; en soles (PEN). Dato financiero: nunca se expone completo. */
    @Column(name = "cci_desembolso", length = 20)
    private String cciDesembolso;

    @Column(name = "fecha_registro_cuenta")
    private java.time.LocalDateTime fechaRegistroCuenta;

    @Column(name = "ingreso_mensual", nullable = false, precision = 12, scale = 2)
    private BigDecimal ingresoMensual;

    /** Ley N° 29733: consentimiento para el tratamiento de datos personales. */
    @Column(name = "consentimiento_datos", nullable = false)
    private boolean consentimientoDatos;

    @Column(name = "fecha_consentimiento")
    private LocalDateTime fechaConsentimiento;

    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @PrePersist
    void alCrear() {
        if (fechaRegistro == null) {
            fechaRegistro = LocalDateTime.now();
        }
    }
}
