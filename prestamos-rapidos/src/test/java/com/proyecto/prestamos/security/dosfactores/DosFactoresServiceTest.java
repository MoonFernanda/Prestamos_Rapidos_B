package com.proyecto.prestamos.security.dosfactores;

import com.proyecto.prestamos.entity.CodigoDosFactores;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.exception.ApiException;
import com.proyecto.prestamos.repository.CodigoDosFactoresRepository;
import com.proyecto.prestamos.service.AuditoriaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class DosFactoresServiceTest {

    private CodigoDosFactoresRepository repo;
    private DosFactoresService servicio;
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        repo = mock(CodigoDosFactoresRepository.class);
        servicio = new DosFactoresService(repo, mock(EnvioCorreoService.class), mock(AuditoriaService.class),
                "secreto-de-prueba", true, 5, 5, 60, 5, 15);
        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail("juan@demo.com");
    }

    private CodigoDosFactores vigente(String codigo) {
        CodigoDosFactores c = new CodigoDosFactores();
        c.setUsuario(usuario);
        c.setCodigoHash(servicio.hmac(1L, codigo));
        c.setExpiraEn(LocalDateTime.now().plusMinutes(5));
        when(repo.findFirstByUsuarioIdAndUsadoFalseAndInvalidadoFalseOrderByFechaCreacionDesc(anyLong()))
                .thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void codigoCorrectoAunqueSeaMinusculaQuedaUsado() {
        CodigoDosFactores c = vigente("4K82B7");
        servicio.verificar(usuario, "4k82b7");
        assertTrue(c.isUsado());
    }

    @Test
    void codigoIncorrectoCuentaIntentosYAlQuintoSeBloquea() {
        CodigoDosFactores c = vigente("4K82B7");
        for (int i = 1; i <= 4; i++) {
            assertEquals("CODIGO_INCORRECTO", assertThrows(ApiException.class,
                    () -> servicio.verificar(usuario, "1A2345")).getCodigo());
        }
        assertEquals("CODIGO_BLOQUEADO", assertThrows(ApiException.class,
                () -> servicio.verificar(usuario, "1A2345")).getCodigo());
        assertTrue(c.isInvalidado());
    }

    @Test
    void codigoVencido() {
        CodigoDosFactores c = vigente("4K82B7");
        c.setExpiraEn(LocalDateTime.now().minusSeconds(1));
        assertEquals("CODIGO_EXPIRADO", assertThrows(ApiException.class,
                () -> servicio.verificar(usuario, "4K82B7")).getCodigo());
    }

    @Test
    void noSePuedeReenviarAntesDeUnMinuto() {
        CodigoDosFactores ultimo = new CodigoDosFactores();
        ultimo.setFechaCreacion(LocalDateTime.now().minusSeconds(10));
        when(repo.findFirstByUsuarioIdOrderByFechaCreacionDesc(1L)).thenReturn(Optional.of(ultimo));
        assertEquals("REENVIO_MUY_PRONTO", assertThrows(ApiException.class,
                () -> servicio.enviarCodigo(usuario, "127.0.0.1")).getCodigo());
    }

    @Test
    void elHashNoContieneElCodigoYDependeDelUsuario() {
        String h = servicio.hmac(1L, "4K82B7");
        assertEquals(64, h.length());
        assertFalse(h.contains("4K82B7"));
        assertNotEquals(h, servicio.hmac(2L, "4K82B7"));
    }
}
