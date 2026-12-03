package com.proyecto.prestamos.dto;

public record ResumenAdminDto(long clientes, long usuarios, long solicitudes, long pendientes,
                              long enEvaluacion, long observadas, long recomendadas,
                              long noRecomendadas, long aprobadas, long rechazadas,
                              long desembolsadas, long prestamosVigentes, long prestamosCancelados) {
}
