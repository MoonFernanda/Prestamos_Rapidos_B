package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.AuditoriaDto;
import com.proyecto.prestamos.dto.PaginaDto;
import com.proyecto.prestamos.entity.Auditoria;
import com.proyecto.prestamos.repository.AuditoriaRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Auditoría (RF25, RNF09). Usa una transacción propia (REQUIRES_NEW)
 * para que el registro quede guardado aunque la operación principal falle.
 */
@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final AuditoriaRepository auditoriaRepository;
    private final DtoMapper mapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(String usuario, String accion, String entidad, Long entidadId, String descripcion) {
        Auditoria a = new Auditoria();
        a.setUsuario(recortar(usuario == null || usuario.isBlank() ? "sistema" : usuario, 120));
        a.setAccion(recortar(accion, 40));
        a.setEntidad(recortar(entidad, 40));
        a.setEntidadId(entidadId);
        a.setDescripcion(recortar(descripcion, 500));
        a.setIp(obtenerIp());
        auditoriaRepository.save(a);
    }

    /** Registra con el usuario autenticado actual (o "sistema"). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(String accion, String entidad, Long entidadId, String descripcion) {
        registrar(usuarioActual(), accion, entidad, entidadId, descripcion);
    }

    @Transactional(readOnly = true)
    public PaginaDto<AuditoriaDto> listar(String usuario, int pagina, int tamanio) {
        PageRequest pr = PageRequest.of(Math.max(pagina, 0), Math.min(Math.max(tamanio, 1), 100));
        Page<Auditoria> page = (usuario == null || usuario.isBlank())
                ? auditoriaRepository.findAllByOrderByFechaDesc(pr)
                : auditoriaRepository.findByUsuarioContainingIgnoreCaseOrderByFechaDesc(usuario.trim(), pr);
        return new PaginaDto<>(page.getContent().stream().map(mapper::auditoria).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    private String usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return "sistema";
        }
        return auth.getName();
    }

    private String obtenerIp() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpServletRequest req = sra.getRequest();
            String reenviada = req.getHeader("X-Forwarded-For");
            return reenviada != null ? reenviada.split(",")[0].trim() : req.getRemoteAddr();
        }
        return "backend";
    }

    private String recortar(String texto, int max) {
        if (texto == null) {
            return null;
        }
        return texto.length() <= max ? texto : texto.substring(0, max);
    }
}
