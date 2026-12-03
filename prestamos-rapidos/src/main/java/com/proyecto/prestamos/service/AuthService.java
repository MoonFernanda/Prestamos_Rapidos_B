package com.proyecto.prestamos.service;

import com.proyecto.prestamos.security.BloqueoLoginService;
import org.springframework.security.authentication.DisabledException;
import com.proyecto.prestamos.exception.ApiException;
import com.proyecto.prestamos.security.dosfactores.DosFactoresService;
import org.springframework.http.HttpStatus;
import com.proyecto.prestamos.dto.ClienteDto;
import com.proyecto.prestamos.dto.ReenviarRegistroRequest;
import com.proyecto.prestamos.dto.RegistroPendienteDto;
import com.proyecto.prestamos.dto.VerificarRegistroRequest;
import com.proyecto.prestamos.security.dosfactores.RegistroPendienteService;
import com.proyecto.prestamos.dto.DesafioDosFactoresDto;
import com.proyecto.prestamos.dto.ReenviarCodigoRequest;
import com.proyecto.prestamos.dto.VerificarCodigoRequest;
import com.proyecto.prestamos.dto.LoginRequest;
import com.proyecto.prestamos.dto.LoginResponse;
import com.proyecto.prestamos.dto.RegistroClienteRequest;
import com.proyecto.prestamos.dto.UsuarioDto;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.repository.ClienteRepository;
import com.proyecto.prestamos.repository.RolRepository;
import com.proyecto.prestamos.repository.UsuarioRepository;
import com.proyecto.prestamos.security.JwtService;
import com.proyecto.prestamos.security.UsuarioActual;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Registro de clientes (RF01) e inicio de sesión con JWT (RF02) y verificación en dos pasos (RF32). */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;
    private final DosFactoresService dosFactores;
    private final RegistroPendienteService registrosPendientes;
    private final ConsultaDniRegistroService consultaDni;
    private final BloqueoLoginService bloqueoLogin;

    /**
     * Paso 1: valida la contraseña. Con 2FA activo envía el código al correo y devuelve un desafío;
     * sin 2FA devuelve directamente la sesión (LoginResponse).
     */
    @Transactional
    public Object login(LoginRequest request, String ip) {
        Usuario u = validarCredenciales(request);
        if (!dosFactores.estaHabilitado()) {
            return completarInicioSesion(u);
        }
        DosFactoresService.Envio envio = dosFactores.enviarCodigo(u, ip);
        auditoria.registrar(u.getEmail(), "LOGIN_PASO_1", "Usuario", u.getId(), "Contraseña correcta; código 2FA enviado");
        return new DesafioDosFactoresDto(true, jwtService.generarDesafioDosFactores(u), envio.correoEnmascarado(),
                envio.expiraEnSegundos(), envio.reenviarEnSegundos());
    }

    /** Paso 2: valida el código del correo y entrega el token de acceso. */
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse verificarDosFactores(VerificarCodigoRequest request) {
        Usuario u = usuarioDelDesafio(request.desafio());
        dosFactores.verificar(u, request.codigo());
        return completarInicioSesion(u);
    }

    @Transactional
    public DesafioDosFactoresDto reenviarCodigo(ReenviarCodigoRequest request, String ip) {
        Usuario u = usuarioDelDesafio(request.desafio());
        DosFactoresService.Envio envio = dosFactores.enviarCodigo(u, ip);
        return new DesafioDosFactoresDto(true, jwtService.generarDesafioDosFactores(u), envio.correoEnmascarado(),
                envio.expiraEnSegundos(), envio.reenviarEnSegundos());
    }

    /** Último paso del inicio de sesión: registra el acceso y emite el token. */
    @Transactional
    public LoginResponse completarInicioSesion(Usuario usuario) {
        Usuario u = usuarioRepository.findById(usuario.getId()).orElseThrow();
        u.setUltimoAcceso(LocalDateTime.now());
        auditoria.registrar(u.getEmail(), "LOGIN", "Usuario", u.getId(),
                dosFactores.estaHabilitado() ? "Inicio de sesión con verificación en dos pasos" : "Inicio de sesión");
        return new LoginResponse(jwtService.generarToken(u), "Bearer", jwtService.getExpiracionSegundos(),
                rutaInicio(u.getRol().getNombre()), mapper.usuario(u));
    }

    private Usuario usuarioDelDesafio(String desafio) {
        try {
            String email = jwtService.obtenerUsuarioDeDesafio(desafio);
            return usuarioRepository.findByEmailIgnoreCase(email).filter(Usuario::isActivo)
                    .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "DESAFIO_INVALIDO",
                            "La sesión de verificación no es válida. Inicie sesión nuevamente"));
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "DESAFIO_EXPIRADO",
                    "El tiempo para ingresar el código terminó. Inicie sesión nuevamente");
        }
    }

    private Usuario validarCredenciales(LoginRequest request) {
        String login = request.usuario().trim();
        bloqueoLogin.exigirNoBloqueado(login);
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(login, request.password()));
        } catch (AuthenticationException e) {
            var fallo = bloqueoLogin.registrarFallo(login);
            auditoria.registrar(login, "LOGIN_FALLIDO", "Usuario", null, fallo.bloqueado()
                    ? "Intento fallido: cuenta bloqueada " + (fallo.segundosBloqueo() / 60) + " min"
                    : "Intento de inicio de sesión fallido (" + fallo.intentosRestantes() + " restantes)");
            if (fallo.bloqueado()) {
                throw new ApiException(HttpStatus.LOCKED, "CUENTA_BLOQUEADA",
                        BloqueoLoginService.mensajeBloqueo(fallo.segundosBloqueo()));
            }
            if (e instanceof DisabledException) {
                throw e;
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INVALIDAS",
                    "Credenciales inválidas. Te quedan " + fallo.intentosRestantes()
                            + (fallo.intentosRestantes() == 1 ? " intento." : " intentos."));
        }
        bloqueoLogin.reiniciar(login);
        return usuarioRepository.findByEmailIgnoreCase(login)
                .or(() -> usuarioRepository.findByDni(login))
                .orElseThrow();
    }

    /** Resultado de confirmar un registro: la cuenta ya creada y el dígito verificador del DNI (si lo dio). */
    public record RegistroConfirmado(ClienteDto cliente, String digitoVerificador) {
    }

    /**
     * Registro, paso 1: valida los datos y envía el código al correo. NO guarda nada en la base de datos;
     * el registro queda pendiente en memoria con la contraseña ya cifrada.
     * Sin @Transactional: no debe mantenerse una transacción abierta mientras se envía el correo.
     */
    public RegistroPendienteDto iniciarRegistro(RegistroClienteRequest r) {
        validarQueNoExista(r);
        // El backend es la fuente de verdad: si el proveedor de DNI responde, se usan SUS nombres y apellidos
        // (el cliente no puede registrar un nombre distinto al del DNI). Si no responde, se usan los enviados.
        String nombres = r.nombres(), apellidos = r.apellidos();
        var oficial = consultaDni.nombresParaRegistro(r.dni());
        if (oficial.isPresent() && !oficial.get().nombres().isBlank() && !oficial.get().apellidos().isBlank()) {
            nombres = oficial.get().nombres();
            apellidos = oficial.get().apellidos();
        }
        RegistroClienteRequest sinClave = new RegistroClienteRequest(r.dni(), nombres, apellidos, r.email(),
                r.celular(), r.ingresoMensual(), r.direccion(), r.ocupacion(), null, r.consentimientoDatos(),
                r.digitoVerificador(), r.departamento(), r.provincia(), r.distrito());
        RegistroPendienteService.Inicio i = registrosPendientes.iniciar(sinClave, passwordEncoder.encode(r.password()));
        return new RegistroPendienteDto(true, i.registroId(), i.correoDestino(), i.codigoExpiraEnSegundos(), i.reenviarEnSegundos());
    }

    public RegistroPendienteDto reenviarCodigoRegistro(ReenviarRegistroRequest request) {
        RegistroPendienteService.Inicio i = registrosPendientes.reenviar(request.registroId());
        return new RegistroPendienteDto(true, i.registroId(), i.correoDestino(), i.codigoExpiraEnSegundos(), i.reenviarEnSegundos());
    }

    /** Registro, paso 2: con el código correcto, recién aquí se crea la cuenta en la base de datos. */
    @Transactional
    public RegistroConfirmado confirmarRegistro(VerificarRegistroRequest request) {
        RegistroPendienteService.Datos datos = registrosPendientes.verificar(request.registroId(), request.codigo());
        ClienteDto cliente = registrarCliente(datos.registro(), datos.passwordHash());
        auditoria.registrar(cliente.email(), "CORREO_VERIFICADO", "Cliente", cliente.id(),
                "Correo confirmado con el código de verificación; cuenta creada");
        return new RegistroConfirmado(cliente, datos.registro().digitoVerificador());
    }

    /** Sesión inmediata tras confirmar el registro (el correo acaba de verificarse con el código). */
    @Transactional
    public LoginResponse iniciarSesionTrasRegistro(String email) {
        return completarInicioSesion(usuarioRepository.findByEmailIgnoreCase(email).orElseThrow());
    }

    private void validarQueNoExista(RegistroClienteRequest r) {
        if (usuarioRepository.existsByDni(r.dni())) {
            throw new ConflictoException("DNI_DUPLICADO", "Ya existe una cuenta con ese DNI");
        }
        if (usuarioRepository.existsByEmailIgnoreCase(r.email())) {
            throw new ConflictoException("CORREO_DUPLICADO", "Ya existe una cuenta con ese correo");
        }
    }

    /** Crea usuario y cliente. Solo se llama con el correo ya verificado. */
    private ClienteDto registrarCliente(RegistroClienteRequest r, String passwordHash) {
        validarQueNoExista(r);   // otra persona pudo registrarse mientras se esperaba el código
        Rol rolCliente = rolRepository.findByNombre(Rol.CLIENTE)
                .orElseThrow(() -> new IllegalStateException("Falta el rol ROLE_CLIENTE"));

        Usuario u = new Usuario();
        u.setDni(r.dni());
        u.setNombres(r.nombres().trim());
        u.setApellidos(r.apellidos().trim());
        u.setEmail(r.email().trim().toLowerCase());
        u.setPasswordHash(passwordHash);
        u.setRol(rolCliente);
        u.setActivo(true);
        u = usuarioRepository.save(u);

        Cliente c = new Cliente();
        c.setUsuario(u);
        c.setCelular(r.celular());
        c.setDireccion(r.direccion());
        c.setOcupacion(r.ocupacion());
        c.setDepartamento(com.proyecto.prestamos.util.peru.UbicacionPeru.departamento(r.departamento()).orElse(r.departamento()));
        c.setProvincia(r.provincia());
        c.setDistrito(r.distrito());
        c.setIngresoMensual(r.ingresoMensual().setScale(2, RoundingMode.HALF_UP));
        c.setConsentimientoDatos(true);
        c.setFechaConsentimiento(LocalDateTime.now());
        c = clienteRepository.save(c);

        auditoria.registrar(u.getEmail(), "REGISTRO_CLIENTE", "Cliente", c.getId(), "Registro de nuevo cliente");
        return mapper.cliente(c);
    }

    @Transactional(readOnly = true)
    public UsuarioDto yo() {
        return mapper.usuario(usuarioActual.usuario());
    }

    /** Página inicial del frontend según el rol. */
    private String rutaInicio(String rol) {
        return switch (rol) {
            case Rol.CLIENTE -> "cliente/inicio.html";
            case Rol.ANALISTA -> "analista/panel.html";
            case Rol.APROBADOR -> "aprobador/panel.html";
            case Rol.ADMIN -> "admin/panel.html";
            default -> "index.html";
        };
    }
}
