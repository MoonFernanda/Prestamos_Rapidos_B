package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.FiltroUsuarios;
import com.proyecto.prestamos.util.verificacion.NormalizadorTexto;
import com.proyecto.prestamos.dto.ResumenAdminDto;
import com.proyecto.prestamos.dto.RolDto;
import com.proyecto.prestamos.dto.UsuarioDto;
import com.proyecto.prestamos.dto.UsuarioRequest;
import com.proyecto.prestamos.entity.Rol;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.EstadoPrestamo;
import com.proyecto.prestamos.entity.enums.EstadoSolicitud;
import com.proyecto.prestamos.exception.ConflictoException;
import com.proyecto.prestamos.exception.DatosInvalidosException;
import com.proyecto.prestamos.exception.RecursoNoEncontradoException;
import com.proyecto.prestamos.repository.*;
import com.proyecto.prestamos.security.UsuarioActual;
import com.proyecto.prestamos.util.Codigos;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Panel del administrador: indicadores, usuarios y roles (RF23, RF24). */
@Service
@RequiredArgsConstructor
public class AdminService {

    private static final String PATRON_PASSWORD = "^(?=.*[A-Z])(?=.*\\d).{8,}$";

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final ClienteRepository clienteRepository;
    private final SolicitudPrestamoRepository solicitudRepository;
    private final PrestamoRepository prestamoRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoria;
    private final DtoMapper mapper;
    private final UsuarioActual usuarioActual;

    @Transactional(readOnly = true)
    public ResumenAdminDto resumen() {
        return new ResumenAdminDto(
                clienteRepository.count(),
                usuarioRepository.count(),
                solicitudRepository.count(),
                solicitudRepository.countByEstado(EstadoSolicitud.PENDIENTE),
                solicitudRepository.countByEstado(EstadoSolicitud.EN_EVALUACION),
                solicitudRepository.countByEstado(EstadoSolicitud.OBSERVADA),
                solicitudRepository.countByEstado(EstadoSolicitud.RECOMENDADA),
                solicitudRepository.countByEstado(EstadoSolicitud.NO_RECOMENDADA),
                solicitudRepository.countByEstado(EstadoSolicitud.APROBADA),
                solicitudRepository.countByEstado(EstadoSolicitud.RECHAZADA),
                solicitudRepository.countByEstado(EstadoSolicitud.DESEMBOLSADA),
                prestamoRepository.countByEstado(EstadoPrestamo.VIGENTE),
                prestamoRepository.countByEstado(EstadoPrestamo.CANCELADO));
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listarUsuarios() {
        return listarUsuarios(null);
    }

    /** READ con filtros validados: texto (nombre, correo o DNI), rol y estado activo. */
    @Transactional(readOnly = true)
    public List<UsuarioDto> listarUsuarios(FiltroUsuarios f) {
        return usuarioRepository.findAllByOrderByApellidosAsc().stream().map(mapper::usuario)
                .filter(u -> cumpleFiltro(u, f)).toList();
    }

    static boolean cumpleFiltro(UsuarioDto u, FiltroUsuarios f) {
        if (f == null) {
            return true;
        }
        if (f.getActivo() != null && u.activo() != f.getActivo()) {
            return false;
        }
        if (f.getRol() != null && !f.getRol().isBlank()) {
            String rol = f.getRol().trim().toUpperCase();
            if (!u.rol().equals(rol.startsWith("ROLE_") ? rol : "ROLE_" + rol)) {
                return false;
            }
        }
        if (f.getTexto() != null && !f.getTexto().isBlank()) {
            String t = NormalizadorTexto.normalizar(f.getTexto());
            return NormalizadorTexto.normalizar(u.nombres() + " " + u.apellidos() + " " + u.email() + " " + u.dni())
                    .contains(t);
        }
        return true;
    }

    @Transactional(readOnly = true)
    public List<RolDto> listarRoles() {
        return rolRepository.findAll().stream()
                .map(r -> new RolDto(r.getId(), r.getNombre(), r.getDescripcion(),
                        usuarioRepository.countByRolNombre(r.getNombre())))
                .toList();
    }

    /** Crea usuarios internos. Los clientes se registran desde la web (RF01). */
    @Transactional
    public UsuarioDto crearUsuario(UsuarioRequest req) {
        Rol rol = obtenerRol(req.rol());
        if (Rol.CLIENTE.equals(rol.getNombre())) {
            throw new DatosInvalidosException("ROL_NO_PERMITIDO",
                    "Los clientes se registran desde la web; aquí solo se crean usuarios internos");
        }
        if (usuarioRepository.existsByDni(req.dni())) {
            throw new ConflictoException("DNI_DUPLICADO", "Ya existe un usuario con ese DNI");
        }
        if (usuarioRepository.existsByEmailIgnoreCase(req.email())) {
            throw new ConflictoException("CORREO_DUPLICADO", "Ya existe un usuario con ese correo");
        }
        validarPassword(req.password(), true);

        Usuario u = new Usuario();
        u.setDni(req.dni());
        u.setNombres(req.nombres().trim());
        u.setApellidos(req.apellidos().trim());
        u.setEmail(req.email().trim().toLowerCase());
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setRol(rol);
        u.setActivo(req.activo() == null || req.activo());
        u = usuarioRepository.save(u);

        auditoria.registrar("USUARIO_CREADO", "Usuario", u.getId(),
                "Creó " + Codigos.usuario(u.getId()) + " con rol " + rol.getNombre());
        return mapper.usuario(u);
    }

    @Transactional
    public UsuarioDto actualizarUsuario(Long id, UsuarioRequest req) {
        Usuario u = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("USUARIO_NO_ENCONTRADO", "No existe el usuario " + id));
        Rol nuevoRol = obtenerRol(req.rol());
        boolean eraCliente = Rol.CLIENTE.equals(u.getRol().getNombre());
        boolean seraCliente = Rol.CLIENTE.equals(nuevoRol.getNombre());
        if (eraCliente != seraCliente) {
            throw new DatosInvalidosException("ROL_NO_PERMITIDO",
                    "No se puede convertir un cliente en usuario interno ni viceversa");
        }
        if (!u.getDni().equals(req.dni()) && usuarioRepository.existsByDni(req.dni())) {
            throw new ConflictoException("DNI_DUPLICADO", "Ya existe un usuario con ese DNI");
        }
        if (!u.getEmail().equalsIgnoreCase(req.email()) && usuarioRepository.existsByEmailIgnoreCase(req.email())) {
            throw new ConflictoException("CORREO_DUPLICADO", "Ya existe un usuario con ese correo");
        }
        if (req.activo() != null && !req.activo() && u.getEmail().equalsIgnoreCase(usuarioActual.email())) {
            throw new DatosInvalidosException("OPERACION_NO_PERMITIDA", "No puede desactivar su propia cuenta");
        }
        validarPassword(req.password(), false);

        String rolAnterior = u.getRol().getNombre();
        u.setDni(req.dni());
        u.setNombres(req.nombres().trim());
        u.setApellidos(req.apellidos().trim());
        u.setEmail(req.email().trim().toLowerCase());
        u.setRol(nuevoRol);
        if (req.activo() != null) {
            u.setActivo(req.activo());
        }
        if (req.password() != null && !req.password().isBlank()) {
            u.setPasswordHash(passwordEncoder.encode(req.password()));
        }

        auditoria.registrar("USUARIO_ACTUALIZADO", "Usuario", u.getId(), "Actualizó " + Codigos.usuario(u.getId()));
        if (!rolAnterior.equals(nuevoRol.getNombre())) {
            auditoria.registrar("ROL_ASIGNADO", "Usuario", u.getId(),
                    "Rol de " + Codigos.usuario(u.getId()) + ": " + rolAnterior + " -> " + nuevoRol.getNombre());
        }
        return mapper.usuario(u);
    }

    private Rol obtenerRol(String nombre) {
        String normalizado = nombre.trim().toUpperCase();
        if (!normalizado.startsWith("ROLE_")) {
            normalizado = "ROLE_" + normalizado;
        }
        return rolRepository.findByNombre(normalizado)
                .orElseThrow(() -> new DatosInvalidosException("ROL_INVALIDO", "Rol no válido: " + nombre));
    }

    private void validarPassword(String password, boolean obligatoria) {
        boolean vacia = password == null || password.isBlank();
        if (obligatoria && vacia) {
            throw new DatosInvalidosException("PASSWORD_REQUERIDA", "Ingrese una contraseña");
        }
        if (!vacia && !password.matches(PATRON_PASSWORD)) {
            throw new DatosInvalidosException("PASSWORD_DEBIL", "Mínimo 8 caracteres, una mayúscula y un número");
        }
    }
}
