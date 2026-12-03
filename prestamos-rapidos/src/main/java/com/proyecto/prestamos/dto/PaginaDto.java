package com.proyecto.prestamos.dto;

import java.util.List;

public record PaginaDto<T>(List<T> contenido, int pagina, int tamanio, long total, int totalPaginas) {
}
