package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.VerificacionIdentidad;
import com.proyecto.prestamos.repository.ClienteRepository;
import com.proyecto.prestamos.repository.UsuarioRepository;
import com.proyecto.prestamos.repository.VerificacionIdentidadRepository;
import com.proyecto.prestamos.service.identidad.ProveedorIdentidad;
import com.proyecto.prestamos.service.identidad.ResultadoConsultaIdentidad;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Proveedor de identidad SIMULADO con Mockito (solo en pruebas). */
class VerificacionIdentidadServiceTest {

    private ProveedorIdentidad proveedor;
    private ClienteRepository clientes;
    private UsuarioRepository usuarios;
    private VerificacionIdentidadRepository verificaciones;
    private VerificacionIdentidadService servicio;

    @BeforeEach
    void preparar() {
        proveedor = mock(ProveedorIdentidad.class);
        clientes = mock(ClienteRepository.class);
        verificaciones = mock(VerificacionIdentidadRepository.class);
        usuarios = mock(UsuarioRepository.class);
        servicio = new VerificacionIdentidadService(proveedor, clientes, usuarios,
                verificaciones, mock(AuditoriaService.class));
        when(proveedor.nombre()).thenReturn("MOCK");
        when(verificaciones.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private void cliente(String dni) {
        Usuario u = new Usuario();
        u.setDni(dni);
        u.setNombres("Juan Carlos");
        u.setApellidos("Pérez Gómez");
        u.setEmail("juan@demo.com");
        Cliente c = new Cliente();
        c.setId(1L);
        c.setUsuario(u);
        when(clientes.findWithUsuarioById(1L)).thenReturn(Optional.of(c));
        when(clientes.getReferenceById(1L)).thenReturn(c);
    }

    @Test
    void sinProveedorConfiguradoQuedaPendiente() {
        cliente("12345678");
        when(proveedor.consultar(anyString())).thenReturn(ResultadoConsultaIdentidad.noConfigurado("sin convenio"));
        assertEquals("PENDIENTE", servicio.verificar(1L, null).estado());
    }

    @Test
    void errorDelProveedorSeRegistraComoErrorDeConsulta() {
        cliente("12345678");
        when(proveedor.consultar(anyString())).thenReturn(ResultadoConsultaIdentidad.error("TIEMPO_ESPERA", "x"));
        var r = servicio.verificar(1L, null);
        assertEquals("ERROR_CONSULTA", r.estado());
        assertEquals("TIEMPO_ESPERA", r.codigoResultado());
    }

    @Test
    void nombresCoincidentesVerificanYDistintosRechazan() {
        cliente("12345678");
        when(proveedor.consultar(anyString()))
                .thenReturn(ResultadoConsultaIdentidad.encontrado("JUAN CARLOS", "PEREZ", "GOMEZ", "op-1"));
        assertEquals("VERIFICADO", servicio.verificar(1L, null).estado());
        when(proveedor.consultar(anyString()))
                .thenReturn(ResultadoConsultaIdentidad.encontrado("JUAN", "PEREZ", "LOPEZ", "op-2"));
        assertEquals("RECHAZADO", servicio.verificar(1L, null).estado());
    }

    @Test
    void dniInvalidoNoConsultaAlProveedor() {
        cliente("11111111");
        assertEquals("RECHAZADO", servicio.verificar(1L, null).estado());
        verify(proveedor, never()).consultar(anyString());
    }

    @Test
    void elModoPruebaQuedaMarcado() {
        cliente("12345678");
        when(proveedor.esModoPrueba()).thenReturn(true);
        when(proveedor.consultar(anyString()))
                .thenReturn(ResultadoConsultaIdentidad.encontrado("JUAN CARLOS", "PEREZ", "GOMEZ", "PRUEBA-1"));
        var r = servicio.verificar(1L, null);
        assertTrue(r.modoPrueba());
        assertTrue(r.mensajeCliente().contains("PRUEBA"));
        verify(verificaciones).save(argThat(VerificacionIdentidad::isModoPrueba));
    }

    @Test
    void digitoVerificadorCorrectoEIncorrecto() {
        cliente("12345678");
        when(proveedor.consultar(anyString()))
                .thenReturn(ResultadoConsultaIdentidad.encontrado("JUAN CARLOS", "PEREZ", "GOMEZ", "3", "op"));
        var ok = servicio.verificar(1L, null, "3");
        assertEquals("VERIFICADO", ok.estado());
        assertEquals("NOMBRES_Y_DIGITO_COINCIDEN", ok.codigoResultado());
        var mal = servicio.verificar(1L, null, "7");
        assertEquals("RECHAZADO", mal.estado());
        assertEquals("DIGITO_NO_COINCIDE", mal.codigoResultado());
    }

    @Test
    void fuentePublicaSinResultadoQuedaPendienteNoRechazada() {
        cliente("12345678");
        when(proveedor.noEncontradoEsConcluyente()).thenReturn(false);
        when(proveedor.consultar(anyString())).thenReturn(ResultadoConsultaIdentidad.noEncontrado(null));
        var r = servicio.verificar(1L, null);
        assertEquals("PENDIENTE", r.estado());
        assertEquals("SIN_DATOS_EN_FUENTE", r.codigoResultado());
    }

    @Test
    void fuenteOficialSinResultadoRechaza() {
        cliente("12345678");
        when(proveedor.noEncontradoEsConcluyente()).thenReturn(true);
        when(proveedor.consultar(anyString())).thenReturn(ResultadoConsultaIdentidad.noEncontrado(null));
        assertEquals("RECHAZADO", servicio.verificar(1L, null).estado());
    }

    // ---------------------------------------------------------------- verificación manual y reintento en login

    @Test
    void verificacionManualQuedaRegistradaComoManualNoComoReniec() {
        cliente("12345678");
        when(usuarios.getReferenceById(50L)).thenReturn(new com.proyecto.prestamos.entity.Usuario());
        var r = servicio.registrarManual(1L, 50L, new com.proyecto.prestamos.dto.VerificacionManualRequest(
                com.proyecto.prestamos.entity.enums.EstadoIdentidad.VERIFICADO, "Se comparó el DNI físico en ventanilla"));
        assertEquals("MANUAL (analista)", r.proveedor());
        assertEquals("VERIFICADO", r.estado());
        assertFalse(r.modoPrueba());
    }

    @Test
    void verificacionManualNoAdmiteResultadoPendiente() {
        cliente("12345678");
        assertThrows(com.proyecto.prestamos.exception.DatosInvalidosException.class, () ->
                servicio.registrarManual(1L, 50L, new com.proyecto.prestamos.dto.VerificacionManualRequest(
                        com.proyecto.prestamos.entity.enums.EstadoIdentidad.PENDIENTE, "observación suficientemente larga")));
    }

    @Test
    void alIniciarSesionSeReintentaSoloSiEstaPendienteYVencido() {
        cliente("12345678");
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "horasReintentoLogin", 24);
        when(proveedor.disponible()).thenReturn(true);
        when(clientes.findByUsuarioId(10L)).thenReturn(Optional.of(clientes.findWithUsuarioById(1L).orElseThrow()));
        when(proveedor.consultar(anyString()))
                .thenReturn(ResultadoConsultaIdentidad.encontrado("JUAN CARLOS", "PEREZ", "GOMEZ", "op"));

        // Sin historial: consulta
        when(verificaciones.findFirstByClienteIdOrderByFechaConsultaDesc(anyLong())).thenReturn(Optional.empty());
        assertTrue(servicio.reintentarEnLogin(10L).isPresent());

        // Con error reciente: espera
        VerificacionIdentidad reciente = new VerificacionIdentidad();
        reciente.setEstado(com.proyecto.prestamos.entity.enums.EstadoIdentidad.ERROR_CONSULTA);
        reciente.setFechaConsulta(java.time.LocalDateTime.now().minusHours(1));
        when(verificaciones.findFirstByClienteIdOrderByFechaConsultaDesc(anyLong())).thenReturn(Optional.of(reciente));
        assertTrue(servicio.reintentarEnLogin(10L).isEmpty());

        // Con error vencido: reintenta
        reciente.setFechaConsulta(java.time.LocalDateTime.now().minusHours(25));
        assertTrue(servicio.reintentarEnLogin(10L).isPresent());

        // Ya verificado: no consulta
        reciente.setEstado(com.proyecto.prestamos.entity.enums.EstadoIdentidad.VERIFICADO);
        assertTrue(servicio.reintentarEnLogin(10L).isEmpty());
    }

    @Test
    void sinProveedorDisponibleNoSeConsultaAlIniciarSesion() {
        when(proveedor.disponible()).thenReturn(false);
        assertTrue(servicio.reintentarEnLogin(10L).isEmpty());
        verify(proveedor, never()).consultar(anyString());
    }

    @Test
    void unDniQueLaFuenteNoTieneNoSeReconsultaAlIniciarSesion() {
        cliente("12345678");
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "horasReintentoLogin", 24);
        when(proveedor.disponible()).thenReturn(true);
        when(clientes.findByUsuarioId(10L)).thenReturn(Optional.of(clientes.findWithUsuarioById(1L).orElseThrow()));
        VerificacionIdentidad sinDatos = new VerificacionIdentidad();
        sinDatos.setEstado(com.proyecto.prestamos.entity.enums.EstadoIdentidad.PENDIENTE);
        sinDatos.setCodigoResultado("SIN_DATOS_EN_FUENTE");
        sinDatos.setFechaConsulta(java.time.LocalDateTime.now().minusDays(3));
        when(verificaciones.findFirstByClienteIdOrderByFechaConsultaDesc(anyLong())).thenReturn(Optional.of(sinDatos));
        assertTrue(servicio.reintentarEnLogin(10L).isEmpty());
        verify(proveedor, never()).consultar(anyString());
    }

    @Test
    void lasConsultasAutomaticasSeDetienenCuandoQuedaSoloLaReserva() {
        cliente("12345678");
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "horasReintentoLogin", 24);
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "cupoRestanteInicial", 99);
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "cupoReserva", 25);
        when(proveedor.disponible()).thenReturn(true);
        when(proveedor.nombre()).thenReturn("Factiliza (proveedor privado, no RENIEC)");
        when(verificaciones.contarConsultasConsumidas(anyString(), any())).thenReturn(74L);   // quedan 25 = la reserva
        assertEquals(25, servicio.consultasRestantes());
        assertTrue(servicio.reintentarEnLogin(10L).isEmpty());
        verify(proveedor, never()).consultar(anyString());
    }

    @Test
    void siNoHabiaProveedorElSiguienteLoginReintentaDeInmediato() {
        cliente("12345678");
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "horasReintentoLogin", 24);
        when(proveedor.disponible()).thenReturn(true);
        when(clientes.findByUsuarioId(10L)).thenReturn(Optional.of(clientes.findWithUsuarioById(1L).orElseThrow()));
        when(proveedor.consultar(anyString()))
                .thenReturn(ResultadoConsultaIdentidad.encontrado("JUAN CARLOS", "PEREZ", "GOMEZ", "op"));
        VerificacionIdentidad sinProveedor = new VerificacionIdentidad();
        sinProveedor.setEstado(com.proyecto.prestamos.entity.enums.EstadoIdentidad.PENDIENTE);
        sinProveedor.setCodigoResultado("PROVEEDOR_NO_CONFIGURADO");
        sinProveedor.setFechaConsulta(java.time.LocalDateTime.now().minusMinutes(1));   // reciente: no esperaría 24 h
        when(verificaciones.findFirstByClienteIdOrderByFechaConsultaDesc(anyLong())).thenReturn(Optional.of(sinProveedor));
        assertTrue(servicio.reintentarEnLogin(10L).isPresent());
        verify(proveedor).consultar(anyString());
    }

    @Test
    void elEstadoDelProveedorExplicaComoConfigurarloSiNoEstaDisponible() {
        when(proveedor.nombre()).thenReturn("NO_CONFIGURADO");
        when(proveedor.disponible()).thenReturn(false);
        var estado = servicio.estadoProveedor();
        assertFalse(estado.disponible());
        assertTrue(estado.ayuda().contains("app.identidad.proveedor"));
        assertNull(estado.consultasRestantes(), "sin cupo configurado no hay límite");
    }
}
