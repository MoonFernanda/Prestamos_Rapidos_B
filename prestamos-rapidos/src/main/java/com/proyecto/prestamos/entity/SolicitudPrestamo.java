package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Solicitud de préstamo (RF04). Estado inicial: PENDIENTE.
 * Guarda una copia del ingreso declarado al momento de solicitar,
 * para que la evaluación sea reproducible aunque el cliente cambie su perfil.
 */
@Entity
@Table(name = "solicitudes_prestamo")
@Getter
@Setter
@NoArgsConstructor
public class SolicitudPrestamo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cliente", nullable = false)
    private Cliente cliente;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "plazo_meses", nullable = false)
    private Integer plazoMeses;

    @Column(nullable = false, length = 255)
    private String motivo;

    @Column(name = "ingreso_declarado", nullable = false, precision = 12, scale = 2)
    private BigDecimal ingresoDeclarado;

    /** Tipo de ingreso (null en solicitudes anteriores: se trata como DEPENDIENTE). */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_ingreso", length = 20)
    private com.proyecto.prestamos.entity.enums.TipoIngreso tipoIngreso;

    /** Ingreso declarado x factor del tipo de ingreso: es el que usa la política de crédito. */
    @Column(name = "ingreso_reconocido", precision = 12, scale = 2)
    private BigDecimal ingresoReconocido;

    /** Productos que respaldan la solicitud (emprendedores). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "solicitud_aval_productos", joinColumns = @JoinColumn(name = "id_solicitud"))
    private java.util.List<ProductoAval> avalProductos = new java.util.ArrayList<>();

    /** TEA en porcentaje (ej. 45.00). */
    @Column(name = "tasa_efectiva_anual", nullable = false, precision = 5, scale = 2)
    private BigDecimal tasaEfectivaAnual;

    @Column(name = "cuota_estimada", nullable = false, precision = 12, scale = 2)
    private BigDecimal cuotaEstimada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSolicitud estado = EstadoSolicitud.PENDIENTE;

    /** Consentimiento para consultar SBS/Buró (simulados) - Ley N° 29733. */
    @Column(name = "consentimiento_consulta", nullable = false)
    private boolean consentimientoConsulta;

    // ---------- Declaración jurada del cliente (null en solicitudes anteriores a esta función) ----------
    @Column(name = "declaracion_jurada")
    private Boolean declaracionJurada;

    @Column(name = "declaracion_jurada_fecha")
    private LocalDateTime declaracionJuradaFecha;

    @Column(name = "declaracion_jurada_ip", length = 45)
    private String declaracionJuradaIp;

    /** Versión del texto aceptado (DeclaracionJurada.VERSION). */
    @Column(name = "declaracion_jurada_version", length = 20)
    private String declaracionJuradaVersion;

    @Column(name = "fecha_solicitud", nullable = false, updatable = false)
    private LocalDateTime fechaSolicitud;

    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion;

    public com.proyecto.prestamos.entity.enums.TipoIngreso getTipoIngresoEfectivo() {
        return tipoIngreso == null ? com.proyecto.prestamos.entity.enums.TipoIngreso.DEPENDIENTE : tipoIngreso;
    }

    /** Ingreso que usa la política: el reconocido, o el declarado si es una solicitud antigua. */
    public BigDecimal getIngresoParaPolitica() {
        return ingresoReconocido != null ? ingresoReconocido : ingresoDeclarado;
    }

    public BigDecimal getValorAval() {
        return avalProductos == null ? BigDecimal.ZERO
                : avalProductos.stream().map(ProductoAval::getValorTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @PrePersist
    void alCrear() {
        fechaSolicitud = LocalDateTime.now();
        fechaActualizacion = fechaSolicitud;
    }

    @PreUpdate
    void alActualizar() {
        fechaActualizacion = LocalDateTime.now();
    }
}
