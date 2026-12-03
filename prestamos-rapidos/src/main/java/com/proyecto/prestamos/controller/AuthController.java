package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.dto.ReenviarRegistroRequest;
import com.proyecto.prestamos.dto.RegistroPendienteDto;
import com.proyecto.prestamos.dto.VerificarRegistroRequest;
import com.proyecto.prestamos.dto.DesafioDosFactoresDto;
import com.proyecto.prestamos.dto.ReenviarCodigoRequest;
import com.proyecto.prestamos.dto.VerificarCodigoRequest;
import jakarta.servlet.http.HttpServletRequest;
import com.proyecto.prestamos.validacion.RegistroClienteValidator;
import com.proyecto.prestamos.validacion.Validadores;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import com.proyecto.prestamos.dto.ClienteDto;
import com.proyecto.prestamos.dto.LoginRequest;
import com.proyecto.prestamos.dto.OlvidoClaveRequest;
import com.proyecto.prestamos.dto.RestablecerClaveRequest;
import com.proyecto.prestamos.security.dosfactores.RecuperacionClaveService;
import com.proyecto.prestamos.dto.LoginResponse;
import com.proyecto.prestamos.dto.RegistroClienteRequest;
import com.proyecto.prestamos.dto.UsuarioDto;
import com.proyecto.prestamos.service.AuthService;
import com.proyecto.prestamos.service.VerificacionIdentidadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RecuperacionClaveService recuperacionClave;
    private final VerificacionIdentidadService identidadService;
    private final RegistroClienteValidator registroValidator;

    /**
     * Spring Validator: se registran los validadores de este controlador. Se ejecutan junto con
     * las anotaciones (@NotNull, @Size...) cuando el parámetro lleva @Valid.
     */
    @InitBinder
    protected void initBinder(WebDataBinder binder) {
        Validadores.registrar(binder, registroValidator);
    }

    /**
     * RF02 + RF32, paso 1: correo o DNI + contraseña. Con 2FA activo responde un DesafioDosFactoresDto
     * (requiereSegundoFactor = true) y envía el código al correo; si no, responde el LoginResponse.
     */
    @PostMapping("/login")
    public Object login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        Object respuesta = authService.login(request, http.getRemoteAddr());
        if (respuesta instanceof LoginResponse sesion) {
            reintentarIdentidad(sesion);   // 2FA desactivado: la sesión ya se emitió
        }
        return respuesta;
    }

    /** RF32, paso 2: desafío + código del correo -> token JWT de acceso. */
    @PostMapping("/2fa/verificar")
    public LoginResponse verificarDosFactores(@Valid @RequestBody VerificarCodigoRequest request) {
        LoginResponse sesion = authService.verificarDosFactores(request);
        reintentarIdentidad(sesion);
        return sesion;
    }

    /**
     * Al iniciar sesión, un cliente con la identidad PENDIENTE o con error de consulta se vuelve a verificar
     * con el proveedor (como máximo una vez por ventana). Un fallo aquí nunca impide iniciar sesión.
     */
    private void reintentarIdentidad(LoginResponse sesion) {
        try {
            identidadService.reintentarEnLogin(sesion.usuario().id());
        } catch (RuntimeException e) {
            log.warn("No se pudo reintentar la verificación de identidad al iniciar sesión: {}", e.getClass().getSimpleName());
        }
    }

/** "Olvidé mi contraseña", paso 1: envía un código al correo (misma respuesta exista o no la cuenta). */
    @PostMapping("/clave/olvido")
    public RecuperacionClaveService.Solicitud olvidoClave(@Valid @RequestBody OlvidoClaveRequest request,
                                                          HttpServletRequest http) {
        return recuperacionClave.solicitar(request.usuario(), http.getRemoteAddr());
    }

    /** "Olvidé mi contraseña", paso 2: con el código correcto guarda la contraseña nueva. */
    @PostMapping("/clave/restablecer")
    public java.util.Map<String, String> restablecerClave(@Valid @RequestBody RestablecerClaveRequest request) {
        recuperacionClave.restablecer(request.usuario(), request.codigo(), request.nuevaPassword());
        return java.util.Map.of("mensaje", "Contraseña actualizada. Ya puedes iniciar sesión.");
    }

    /** Envía un código nuevo (respeta la espera entre envíos y el límite por ventana de tiempo). */
    @PostMapping("/2fa/reenviar")
    public DesafioDosFactoresDto reenviarCodigo(@Valid @RequestBody ReenviarCodigoRequest request, HttpServletRequest http) {
        return authService.reenviarCodigo(request, http.getRemoteAddr());
    }

    /**
     * RF01, paso 1: valida los datos y envía un código al correo. La cuenta TODAVÍA NO se crea
     * (nada se guarda en la base de datos hasta verificar el correo).
     */
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RegistroPendienteDto registro(@Valid @RequestBody RegistroClienteRequest request) {
        return authService.iniciarRegistro(request);
    }

    /** RF01, reenvío del código del registro pendiente. */
    @PostMapping("/registro/reenviar")
    public RegistroPendienteDto reenviarRegistro(@Valid @RequestBody ReenviarRegistroRequest request) {
        return authService.reenviarCodigoRegistro(request);
    }

    /**
     * RF01, paso 2: con el código correcto se crea la cuenta y se inicia la sesión.
     * Después (transacción ya confirmada) se intenta verificar la identidad con el proveedor;
     * si falla o no está configurado, la identidad queda PENDIENTE o con ERROR_CONSULTA.
     */
    @PostMapping("/registro/verificar")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse verificarRegistro(@Valid @RequestBody VerificarRegistroRequest request) {
        AuthService.RegistroConfirmado confirmado = authService.confirmarRegistro(request);
        ClienteDto cliente = confirmado.cliente();
        try {
            identidadService.verificar(cliente.id(), null, confirmado.digitoVerificador());
        } catch (RuntimeException e) {
            log.warn("No se pudo registrar la verificación de identidad del cliente {}: {}",
                    cliente.id(), e.getClass().getSimpleName());
        }
        return authService.iniciarSesionTrasRegistro(cliente.email());
    }


    /** Datos del usuario autenticado. */
    @GetMapping("/me")
    public UsuarioDto yo() {
        return authService.yo();
    }
}
