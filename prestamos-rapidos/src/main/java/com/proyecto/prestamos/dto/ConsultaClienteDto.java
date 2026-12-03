package com.proyecto.prestamos.dto;

import java.util.List;

/**
 * Lo que ve el analista al buscar por DNI: datos del cliente, reportes
 * SBS/Buró simulados (o el motivo por el que no hay) y sus solicitudes.
 */
public record ConsultaClienteDto(ClienteDto cliente, ConsultaSbsDto sbs, String sbsMensaje,
                                 ConsultaBuroDto buro, String buroMensaje,
                                 List<SolicitudDto> solicitudes) {
}
