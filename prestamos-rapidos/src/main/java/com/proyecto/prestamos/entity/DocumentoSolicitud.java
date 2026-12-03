package com.proyecto.prestamos.entity;

import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import com.proyecto.prestamos.entity.enums.NivelCoincidencia;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.entity.enums.TipoServicio;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Documento adjunto a una solicitud: boleta de pago (ingreso) o recibo de luz, agua o gas (domicilio).
 * El archivo se guarda en disco (app.documentos.directorio); la base de datos guarda
 * sus metadatos, su huella SHA-256 y el resultado de la verificación del analista.
 * Una solicitud tiene como máximo un documento de cada tipo.
 */
@Entity
@Table(name = "documentos_solicitud",
        uniqueConstraints = @UniqueConstraint(name = "uk_documento_solicitud_tipo",
                columnNames = {"id_solicitud", "tipo"}))
@Getter
@Setter
@NoArgsConstructor
public class DocumentoSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_documento")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudPrestamo solicitud;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoDocumento tipo;

    /** Nombre con el que el cliente subió el archivo (solo para mostrarlo). */
    @Column(name = "nombre_original", nullable = false, length = 255)
    private String nombreOriginal;

    /** Nombre interno en disco (UUID); evita colisiones y rutas manipuladas. */
    @Column(name = "nombre_almacenado", nullable = false, length = 120)
    private String nombreAlmacenado;

    @Column(name = "tipo_contenido", nullable = false, length = 60)
    private String tipoContenido;

    @Column(name = "tamanio_bytes", nullable = false)
    private Long tamanioBytes;

    /** Huella del archivo para comprobar que no fue alterado. */
    @Column(name = "hash_sha256", nullable = false, length = 64)
    private String hashSha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_verificacion", nullable = false, length = 25)
    private EstadoDocumento estadoVerificacion = EstadoDocumento.PENDIENTE;

    @Column(length = 500)
    private String observacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_verificador")
    private Usuario verificador;

    // ---------- Datos del documento (declarados por el cliente y confirmados por el revisor) ----------

    /** Solo recibos: luz, agua o gas. */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_servicio", length = 10)
    private TipoServicio tipoServicio;

    /** La vigencia se calcula con esta fecha, no con la fecha de carga. */
    @Column(name = "fecha_emision")
    private LocalDate fechaEmision;

    /** Solo boletas: periodo de pago "AAAA-MM". */
    @Column(length = 7)
    private String periodo;

    /** Solo boletas: empleador que figura en el documento. */
    @Column(length = 150)
    private String empleador;

    /** Solo boletas: monto neto que figura en el documento. */
    @Column(name = "monto_documento", precision = 12, scale = 2)
    private BigDecimal montoDocumento;

    /** Titular que figura en el documento (trabajador o titular del suministro). */
    @Column(name = "titular_documento", length = 150)
    private String titularDocumento;

    /** Solo recibos: dirección del suministro tal como aparece en el recibo. */
    @Column(name = "direccion_documento", length = 300)
    private String direccionDocumento;

    /** false cuando el recibo está a nombre de un familiar u otra persona (requiere revisión adicional). */
    @Column(name = "titular_es_cliente")
    private Boolean titularEsCliente;

    @Column(name = "parentesco_titular", length = 60)
    private String parentescoTitular;

    // ---------- Resultado de la comparación automática (solo orienta al revisor) ----------

    @Enumerated(EnumType.STRING)
    @Column(name = "coincidencia_direccion", length = 15)
    private NivelCoincidencia coincidenciaDireccion;

    @Column(name = "similitud_direccion")
    private Integer similitudDireccion;

    /** Fecha en que el archivo se eliminó por la política de conservación (los metadatos se mantienen). */
    @Column(name = "fecha_eliminacion_archivo")
    private LocalDateTime fechaEliminacionArchivo;

    @Column(name = "fecha_subida", nullable = false)
    private LocalDateTime fechaSubida;

    @Column(name = "fecha_verificacion")
    private LocalDateTime fechaVerificacion;

    @PrePersist
    void alCrear() {
        if (fechaSubida == null) {
            fechaSubida = LocalDateTime.now();
        }
    }
}
