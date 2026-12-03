package com.proyecto.prestamos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Producto que un emprendedor ofrece como respaldo (aval) de su solicitud. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductoAval {

    @Column(name = "nombre", nullable = false, length = 80)
    private String nombre;

    @Column(name = "cantidad", nullable = false)
    private Integer cantidad;

    @Column(name = "valor_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorUnitario;

    public BigDecimal getValorTotal() {
        return valorUnitario.multiply(BigDecimal.valueOf(cantidad));
    }
}
