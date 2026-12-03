package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.PagoDto;
import com.proyecto.prestamos.dto.PagoRequest;
import com.proyecto.prestamos.entity.*;
import com.proyecto.prestamos.entity.enums.EstadoCuota;
import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import com.proyecto.prestamos.exception.AccesoDenegadoException;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.repository.CuotaRepository;
import com.proyecto.prestamos.repository.PagoRepository;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.service.PasarelaPagosService.ResultadoPasarela;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Cobro de cuotas (RF21): orden, duplicados, fallos de la pasarela, cancelación del préstamo y acceso. */
class PagoServiceTest {

    private PasarelaPagosService pasarela;
    private AuditoriaService auditoria;
    private UsuarioActual usuarioActual;
    private PagoService servicio;
    private Prestamo prestamo;
    private Cuota c1;
    private Cuota c2;

    private Cuota cuota(long id, int numero) {
        Cuota c = new Cuota();
        c.setId(id);
        c.setNumero(numero);
        c.setPrestamo(prestamo);
        c.setEstado(EstadoCuota.PENDIENTE);
        c.setMontoCuota(new BigDecimal("380.84"));
        return c;
    }

    @BeforeEach
    void preparar() {
        CuotaRepository cuotas = mock(CuotaRepository.class);
        PagoRepository pagos = mock(PagoRepository.class);
        pasarela = mock(PasarelaPagosService.class);
        auditoria = mock(AuditoriaService.class);
        DtoMapper mapper = mock(DtoMapper.class);
        usuarioActual = mock(UsuarioActual.class);
        servicio = new PagoService(cuotas, pagos, mock(ClienteService.class), pasarela, auditoria, mapper, usuarioActual);

        Usuario ana = new Usuario();
        ana.setEmail("ana@demo.com");
        Cliente cliente = new Cliente();
        cliente.setUsuario(ana);
        SolicitudPrestamo solicitud = new SolicitudPrestamo();
        solicitud.setCliente(cliente);
        prestamo = new Prestamo();
        prestamo.setId(7L);
        prestamo.setSolicitud(solicitud);
        prestamo.setEstado(EstadoPrestamo.VIGENTE);
        prestamo.setFechaCreacion(LocalDateTime.of(2026, 11, 1, 10, 0));
        c1 = cuota(1L, 1);
        c2 = cuota(2L, 2);

        when(usuarioActual.tieneRol(Rol.CLIENTE)).thenReturn(true);
        when(usuarioActual.email()).thenReturn("ana@demo.com");
        when(usuarioActual.usuario()).thenReturn(ana);
        when(cuotas.findById(1L)).thenReturn(Optional.of(c1));
        when(cuotas.findById(2L)).thenReturn(Optional.of(c2));
        when(cuotas.findFirstByPrestamoIdAndEstadoNotOrderByNumeroAsc(7L, EstadoCuota.PAGADA))
                .thenAnswer(i -> Stream.of(c1, c2).filter(c -> c.getEstado() != EstadoCuota.PAGADA).findFirst());
        when(cuotas.countByPrestamoIdAndEstadoNot(7L, EstadoCuota.PAGADA))
                .thenAnswer(i -> Stream.of(c1, c2).filter(c -> c.getEstado() != EstadoCuota.PAGADA).count());
        when(pagos.save(any(Pago.class))).thenAnswer(i -> i.getArgument(0));
        when(mapper.pago(any(Pago.class), any())).thenAnswer(i -> {
            Pago p = i.getArgument(0);
            return new PagoDto(1L, p.getReferenciaExterna(), 1L, 1, "PRE", p.getMonto(), p.getEstado().name(),
                    p.getMedioPago(), null, i.getArgument(1));
        });
        when(pasarela.procesarCobro(any())).thenReturn(new ResultadoPasarela(true, "PAS-FAKE-OK", "ok"));
    }

    @Test
    void unPagoExitosoMarcaLaCuotaPagadaYGuardaElMedioRecortado() {
        PagoDto pago = servicio.pagarCuota(1L, new PagoRequest("  Yape (simulado) "));
        assertEquals("EXITOSO", pago.estado());
        assertEquals("Yape (simulado)", pago.medioPago());
        assertEquals(EstadoCuota.PAGADA, c1.getEstado());
        verify(auditoria).registrar(eq("PAGO_CUOTA"), anyString(), any(), anyString());
    }

    @Test
    void sinMedioSeUsaTarjetaSimulada() {
        assertEquals("Tarjeta simulada", servicio.pagarCuota(1L, null).medioPago());
    }

    @Test
    void noSePuedePagarUnaCuotaFueraDeOrden() {
        ConflictoException ex = assertThrows(ConflictoException.class, () -> servicio.pagarCuota(2L, null));
        assertEquals("CUOTA_FUERA_DE_ORDEN", ex.getCodigo());
        assertEquals(EstadoCuota.PENDIENTE, c2.getEstado());
    }

    @Test
    void unPagoFallidoDejaLaCuotaPendienteYPermiteReintentar() {
        when(pasarela.procesarCobro(any())).thenReturn(new ResultadoPasarela(false, "PAS-FAKE-X", "PASARELA_FALLIDA"));
        PagoDto fallido = servicio.pagarCuota(1L, null);
        assertEquals("FALLIDO", fallido.estado());
        assertEquals(EstadoCuota.PENDIENTE, c1.getEstado());
        verify(auditoria).registrar(eq("PAGO_FALLIDO"), anyString(), any(), anyString());

        when(pasarela.procesarCobro(any())).thenReturn(new ResultadoPasarela(true, "PAS-FAKE-OK", "ok"));
        assertEquals("EXITOSO", servicio.pagarCuota(1L, null).estado());
        assertEquals(EstadoCuota.PAGADA, c1.getEstado());
    }

    @Test
    void unaCuotaPagadaNoPuedePagarseDeNuevo() {
        servicio.pagarCuota(1L, null);
        ConflictoException ex = assertThrows(ConflictoException.class, () -> servicio.pagarCuota(1L, null));
        assertEquals("CUOTA_YA_PAGADA", ex.getCodigo());
    }

    @Test
    void alPagarLaUltimaCuotaElPrestamoQuedaCancelado() {
        servicio.pagarCuota(1L, null);
        servicio.pagarCuota(2L, null);
        assertEquals(EstadoPrestamo.CANCELADO, prestamo.getEstado());
        verify(auditoria).registrar(eq("PRESTAMO_CANCELADO"), anyString(), any(), anyString());
        ConflictoException ex = assertThrows(ConflictoException.class, () -> servicio.pagarCuota(2L, null));
        assertEquals("PRESTAMO_NO_VIGENTE", ex.getCodigo());
    }

    @Test
    void otroClienteNoPuedePagarUnaCuotaAjena() {
        when(usuarioActual.email()).thenReturn("luis@demo.com");
        assertThrows(AccesoDenegadoException.class, () -> servicio.pagarCuota(1L, null));
        verifyNoInteractions(pasarela);
    }
}
