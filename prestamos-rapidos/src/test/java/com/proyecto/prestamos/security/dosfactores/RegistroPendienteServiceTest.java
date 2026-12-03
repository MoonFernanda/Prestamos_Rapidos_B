package com.proyecto.prestamos.security.dosfactores;

import com.proyecto.prestamos.dto.RegistroClienteRequest;
import com.proyecto.prestamos.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** El registro no entrega datos para crear la cuenta hasta que el código del correo sea correcto. */
class RegistroPendienteServiceTest {

    private EnvioCorreoService correo;
    private RegistroPendienteService servicio;

    @BeforeEach
    void preparar() {
        correo = mock(EnvioCorreoService.class);
        when(correo.destinoReal(anyString())).thenAnswer(i -> i.getArgument(0));
        servicio = new RegistroPendienteService(correo, "secreto-de-prueba", 5, 5, 60, 5, 15, 100);
    }

    private static RegistroClienteRequest registro() {
        return new RegistroClienteRequest("12345678", "Ana", "Torres", "ana@gmail.com", "987654321",
                new BigDecimal("3000"), "Av. X 1, Ate", null, null, true, null, "Lima", "Lima", "Ate");
    }

    private String codigoEnviado() {
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(correo, atLeastOnce()).enviarCodigo(anyString(), anyString(), codigo.capture(), anyInt(), anyString());
        return codigo.getValue();
    }

    @Test
    void codigoCorrectoEntregaLosDatosUnaSolaVez() {
        var inicio = servicio.iniciar(registro(), "hash-bcrypt");
        var datos = servicio.verificar(inicio.registroId(), codigoEnviado().toLowerCase());
        assertEquals("hash-bcrypt", datos.passwordHash());
        assertNull(datos.registro().password(), "la contraseña en claro no se conserva");
        assertEquals(0, servicio.enCurso());
        assertEquals("REGISTRO_EXPIRADO", assertThrows(ApiException.class,
                () -> servicio.verificar(inicio.registroId(), "1A2345")).getCodigo());
    }

    @Test
    void codigoIncorrectoNoCreaNadaYAlQuintoIntentoSeElimina() {
        var inicio = servicio.iniciar(registro(), "h");
        String malo = codigoEnviado().equals("1A2345") ? "1A2346" : "1A2345";
        for (int i = 1; i <= 4; i++) {
            assertEquals("CODIGO_INCORRECTO", assertThrows(ApiException.class,
                    () -> servicio.verificar(inicio.registroId(), malo)).getCodigo());
        }
        assertEquals("REGISTRO_BLOQUEADO", assertThrows(ApiException.class,
                () -> servicio.verificar(inicio.registroId(), malo)).getCodigo());
        assertEquals(0, servicio.enCurso());
    }

    @Test
    void siElCorreoFallaNoQuedaRegistroPendiente() {
        doThrow(new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "CORREO_NO_ENVIADO", "x"))
                .when(correo).enviarCodigo(anyString(), anyString(), anyString(), anyInt(), anyString());
        assertThrows(ApiException.class, () -> servicio.iniciar(registro(), "h"));
        assertEquals(0, servicio.enCurso());
    }

    @Test
    void noSePuedeReenviarAntesDeUnMinuto() {
        var inicio = servicio.iniciar(registro(), "h");
        assertEquals("REENVIO_MUY_PRONTO", assertThrows(ApiException.class,
                () -> servicio.reenviar(inicio.registroId())).getCodigo());
    }
}
