package com.proyecto.prestamos.dto;

/** Datos de "Crédito Ágil" para recibir el pago de una cuota (cobro). Todo es FICTICIO (uso académico). */
public record IdentidadBancariaDto(String razonSocial, String ruc, String banco, String numeroCuenta,
                                   String cci, String yapeCelular, String yapeTitular, String aviso) {
}
