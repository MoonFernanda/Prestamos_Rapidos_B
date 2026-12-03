package com.proyecto.prestamos.service;

import com.proyecto.prestamos.dto.ValidacionDesembolsoDto;
import com.proyecto.prestamos.dto.ValidacionDesembolsoDto.Requisito;
import com.proyecto.prestamos.entity.Cliente;
import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.SolicitudPrestamo;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.EstadoDocumento;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.repository.DocumentoSolicitudRepository;
import com.proyecto.prestamos.util.Codigos;
import com.proyecto.prestamos.util.peru.CciPeru;
import com.proyecto.prestamos.util.peru.UbicacionPeru;
import com.proyecto.prestamos.util.verificacion.ValidadorDni;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Validaciones de la pasarela de pagos antes del desembolso:
 * cliente ubicado en el Perú, identificación y celular peruanos, constancia de ingresos (boleta validada),
 * identidad verificada, tope del monto según el sueldo sustentado, domicilio respaldado (recibo validado) y cuenta destino
 * peruana en soles (CCI).
 */
@Service
@RequiredArgsConstructor
public class ValidacionDesembolsoService {

    private final DocumentoSolicitudRepository documentoRepository;
    private final SolicitudService solicitudService;
    private final PoliticaCredito politica;
    private final com.proyecto.prestamos.repository.VerificacionIdentidadRepository identidadRepository;

    /** Si es false, la identidad no es requisito del desembolso (no recomendado en producción). */
    @org.springframework.beans.factory.annotation.Value("${app.identidad.exigir-para-desembolso}")
    private boolean exigirIdentidad;

    /** En el entorno académico se aceptan verificaciones del proveedor de PRUEBAS (datos ficticios). */
    @org.springframework.beans.factory.annotation.Value("${app.identidad.aceptar-modo-prueba}")
    private boolean aceptarModoPrueba;
    private final com.proyecto.prestamos.repository.DecisionComiteRepository decisionRepository;

    @Transactional(readOnly = true)
    public ValidacionDesembolsoDto validar(Long solicitudId) {
        return validar(solicitudService.obtener(solicitudId));
    }

    @Transactional(readOnly = true)
    public ValidacionDesembolsoDto validar(SolicitudPrestamo s) {
        Cliente c = s.getCliente();
        Usuario u = c.getUsuario();
        List<Requisito> r = new ArrayList<>();

        boolean ubicacion = UbicacionPeru.esDepartamento(c.getDepartamento())
                && UbicacionPeru.esNombreLugar(c.getProvincia()) && UbicacionPeru.esNombreLugar(c.getDistrito());
        r.add(new Requisito("UBICACION_PERU", "Cliente con domicilio en el Perú", ubicacion, ubicacion
                ? c.getDistrito() + ", " + c.getProvincia() + ", " + c.getDepartamento() + " — Perú"
                : "Falta registrar departamento, provincia y distrito del Perú en el perfil del cliente"));

        boolean dni = ValidadorDni.esValido(u.getDni());
        r.add(new Requisito("DNI_PERU", "Documento de identidad peruano (DNI)", dni,
                dni ? "DNI " + ValidadorDni.enmascarar(u.getDni()) : "El DNI no tiene un formato válido"));

        if (exigirIdentidad) {
            r.add(requisitoIdentidad(c));
        }

        boolean celular = c.getCelular() != null && c.getCelular().matches("9\\d{8}");
        r.add(new Requisito("CELULAR_PERU", "Celular peruano (+51)", celular,
                celular ? "+51 " + c.getCelular().substring(0, 3) + " *** " + c.getCelular().substring(6)
                        : "El celular debe tener 9 dígitos y empezar con 9"));

        List<DocumentoSolicitud> docs = documentoRepository.findBySolicitudIdOrderByTipoAsc(s.getId());
        DocumentoSolicitud boleta = documento(docs, TipoDocumento.BOLETA_PAGO);
        boolean ingresos = boleta != null && boleta.getEstadoVerificacion() == EstadoDocumento.VALIDADO;
        r.add(new Requisito("CONSTANCIA_INGRESOS", "Constancia de ingresos (boleta de pago validada)", ingresos,
                ingresos ? "Neto S/ " + boleta.getMontoDocumento() + (boleta.getPeriodo() != null ? " · periodo " + boleta.getPeriodo() : "")
                        + (boleta.getVerificador() != null ? " · validada por " + boleta.getVerificador().getNombreCompleto() : "")
                        : boleta == null ? "No se adjuntó la boleta de pago" : "La boleta está en estado " + boleta.getEstadoVerificacion()));

        // Tope según el sueldo SUSTENTADO (neto de la boleta validada), no solo el declarado
        java.math.BigDecimal neto = ingresos ? boleta.getMontoDocumento() : null;
        boolean automatica = decisionRepository.findFirstBySolicitudIdOrderByFechaDesc(s.getId())
                .map(d -> UsuarioSistemaService.esSistema(d.getAprobador())).orElse(false);
        if (neto == null) {
            r.add(new Requisito("TOPE_SEGUN_SUELDO", "Monto dentro del tope según el sueldo sustentado", false,
                    "Se calcula con el neto de la boleta de pago validada"));
        } else {
            java.math.BigDecimal tope = politica.topePara(neto);
            boolean dentro = s.getMonto().compareTo(tope) <= 0;
            boolean sueldoMinimoAuto = !automatica || neto.compareTo(politica.getAutoIngresoMinimo()) >= 0;
            r.add(new Requisito("TOPE_SEGUN_SUELDO", "Monto dentro del tope según el sueldo sustentado", dentro && sueldoMinimoAuto,
                    !dentro ? "El monto S/ " + s.getMonto() + " supera el tope de S/ " + tope + " para un sueldo neto de S/ " + neto
                            : !sueldoMinimoAuto ? "Aprobación automática: la boleta sustenta S/ " + neto
                            + " y el mínimo es S/ " + politica.getAutoIngresoMinimo()
                            : "S/ " + s.getMonto() + " de un tope de S/ " + tope + " (sueldo neto S/ " + neto + ")"));
        }

        DocumentoSolicitud recibo = documento(docs, TipoDocumento.RECIBO_SERVICIO);
        boolean domicilio = recibo != null && recibo.getEstadoVerificacion() == EstadoDocumento.VALIDADO;
        r.add(new Requisito("DOMICILIO_RESPALDADO", "Domicilio respaldado (recibo de servicio validado)", domicilio,
                domicilio ? "Recibo de " + (recibo.getTipoServicio() == null ? "servicio" : recibo.getTipoServicio().getDescripcion().toLowerCase())
                        : recibo == null ? "No se adjuntó el recibo" : "El recibo está en estado " + recibo.getEstadoVerificacion()));

        String errorCci = c.getCciDesembolso() == null ? "El cliente no registró su cuenta (CCI) para el desembolso"
                : CciPeru.error(c.getCciDesembolso()).orElse(null);
        r.add(new Requisito("CUENTA_PERU_PEN", "Cuenta destino peruana en soles (CCI)", errorCci == null,
                errorCci == null ? CciPeru.entidad(c.getCciDesembolso()).orElse("") + " · " + CciPeru.enmascarar(c.getCciDesembolso())
                        + " · " + CciPeru.MONEDA : errorCci));

        boolean apto = r.stream().allMatch(Requisito::cumple);
        return new ValidacionDesembolsoDto(s.getId(), Codigos.solicitud(s.getId(), s.getFechaSolicitud()), apto, r);
    }

    /** La identidad debe estar VERIFICADA (por el proveedor autorizado o manualmente por un analista). */
    private Requisito requisitoIdentidad(Cliente c) {
        var v = identidadRepository.findFirstByClienteIdOrderByFechaConsultaDesc(c.getId()).orElse(null);
        String titulo = "Identidad verificada (DNI)";
        if (v == null) {
            return new Requisito("IDENTIDAD_VERIFICADA", titulo, false,
                    "Aún no se verificó la identidad: un analista puede verificarla manualmente");
        }
        boolean estadoOk = v.getEstado() == com.proyecto.prestamos.entity.enums.EstadoIdentidad.VERIFICADO;
        boolean pruebaOk = !v.isModoPrueba() || aceptarModoPrueba;
        String origen = v.getProveedor() + (v.isModoPrueba() ? " · PRUEBA" : "");
        if (estadoOk && pruebaOk) {
            return new Requisito("IDENTIDAD_VERIFICADA", titulo, true, origen + " · " + v.getFechaConsulta().toLocalDate());
        }
        return new Requisito("IDENTIDAD_VERIFICADA", titulo, false, estadoOk
                ? "La verificación es de PRUEBA y no tiene validez en este entorno (" + origen + ")"
                : "Estado de la identidad: " + v.getEstado() + (v.getDetalle() == null ? "" : " — " + v.getDetalle()));
    }

    private static DocumentoSolicitud documento(List<DocumentoSolicitud> docs, TipoDocumento tipo) {
        return docs.stream().filter(d -> d.getTipo() == tipo).findFirst().orElse(null);
    }
}
