package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.IdentidadBancariaDto;
import com.proyecto.prestamos.dto.PagoDto;
import com.proyecto.prestamos.dto.PagoRequest;
import com.proyecto.prestamos.dto.PrestamoDto;
import com.proyecto.prestamos.service.PagoService;
import com.proyecto.prestamos.service.PrestamoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Préstamos, cuotas y pagos (RF20, RF21, RF22). */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CLIENTE','ADMIN')")
public class PrestamoController {

    private final PrestamoService prestamoService;
    private final PagoService pagoService;

    @GetMapping("/prestamos")
    public List<PrestamoDto> listar() {
        return prestamoService.listar();
    }

    @GetMapping("/prestamos/{id}")
    public PrestamoDto detalle(@PathVariable Long id) {
        return prestamoService.detalle(id);
    }

    @PostMapping("/cuotas/{cuotaId}/pago")
    public PagoDto pagarCuota(@PathVariable Long cuotaId, @RequestBody(required = false) PagoRequest request) {
        return pagoService.pagarCuota(cuotaId, request);
    }

    @GetMapping("/pagos")
    public List<PagoDto> pagos() {
        return pagoService.listar();
    }

    /** Datos de Crédito Ágil para pagar por Yape o transferencia/tarjeta (todo FICTICIO, uso académico). */
    @GetMapping("/pagos/identidad-bancaria")
    public IdentidadBancariaDto identidadBancaria() {
        return pagoService.identidadBancaria();
    }

    /** QR de referencia (PNG) con el monto y la cuota, para pagar por Yape. SIMULADO. */
    @GetMapping("/cuotas/{cuotaId}/qr-yape")
    public ResponseEntity<byte[]> qrYape(@PathVariable Long cuotaId) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(pagoService.qrYape(cuotaId));
    }
}
