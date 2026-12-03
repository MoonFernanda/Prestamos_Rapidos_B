package com.proyecto.prestamos.service;

import com.proyecto.prestamos.entity.DocumentoSolicitud;
import com.proyecto.prestamos.entity.Usuario;
import com.proyecto.prestamos.entity.enums.NivelCoincidencia;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.util.verificacion.ComparadorDirecciones;
import com.proyecto.prestamos.util.verificacion.NormalizadorTexto;
import com.proyecto.prestamos.util.verificacion.ReglasVigencia;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Reglas de revisión de documentos (no aprueba nada por sí solo):
 *  - BLOQUEOS: impiden marcar el documento como VALIDADO (falta un dato clave, documento vencido...).
 *  - ALERTAS: permiten validar, pero el revisor debe justificar su decisión por escrito.
 * Las reglas son configurables en application.properties (app.verificacion.*).
 */
@Component
public class EvaluadorDocumentos {

    /** Resultado de evaluar un documento. */
    public record Evaluacion(List<String> bloqueos, List<String> alertas,
                             NivelCoincidencia coincidencia, Integer similitud, Boolean titularEsCliente) {
        public boolean tieneObservaciones() {
            return !alertas.isEmpty();
        }
    }

    private static final Set<String> CONECTORES = Set.of("de", "del", "la", "las", "los", "y");

    private final int maxMesesRecibo;
    private final int maxMesesBoleta;
    private final BigDecimal toleranciaIngreso;
    private final boolean permitirTitularTercero;

    public EvaluadorDocumentos(@Value("${app.verificacion.recibo-antiguedad-max-meses}") int maxMesesRecibo,
                               @Value("${app.verificacion.boleta-antiguedad-max-meses}") int maxMesesBoleta,
                               @Value("${app.verificacion.tolerancia-ingreso-porcentaje}") BigDecimal toleranciaIngreso,
                               @Value("${app.verificacion.permitir-titular-tercero}") boolean permitirTitularTercero) {
        this.maxMesesRecibo = maxMesesRecibo;
        this.maxMesesBoleta = maxMesesBoleta;
        this.toleranciaIngreso = toleranciaIngreso;
        this.permitirTitularTercero = permitirTitularTercero;
    }

    public Evaluacion evaluar(DocumentoSolicitud d, LocalDate hoy) {
        Usuario u = d.getSolicitud().getCliente().getUsuario();
        return d.getTipo() == TipoDocumento.BOLETA_PAGO
                ? evaluarBoleta(d, u, hoy)
                : evaluarRecibo(d, u, d.getSolicitud().getCliente().getDireccion(), hoy);
    }

    private Evaluacion evaluarBoleta(DocumentoSolicitud d, Usuario u, LocalDate hoy) {
        List<String> bloqueos = new ArrayList<>();
        List<String> alertas = new ArrayList<>();
        if (d.getMontoDocumento() == null) {
            bloqueos.add("Registre el monto neto que figura en la boleta");
        }
        if (d.getPeriodo() == null && d.getFechaEmision() == null) {
            bloqueos.add("Registre el periodo de pago o la fecha de emisión de la boleta");
        } else {
            boolean vigente = d.getPeriodo() != null
                    ? ReglasVigencia.periodoVigente(d.getPeriodo(), hoy, maxMesesBoleta)
                    : ReglasVigencia.esVigente(d.getFechaEmision(), hoy, maxMesesBoleta);
            if (!vigente) {
                bloqueos.add("La boleta no corresponde a los últimos " + maxMesesBoleta
                        + " meses o tiene fecha futura: solicite una boleta reciente");
            }
        }
        if (d.getSolicitud().getTipoIngresoEfectivo().esFormal() && (d.getEmpleador() == null || d.getEmpleador().isBlank())) {
            alertas.add("No se registró el empleador que figura en la boleta");
        }
        Boolean titularOk = null;
        if (d.getTitularDocumento() != null && !d.getTitularDocumento().isBlank()) {
            titularOk = mismoTitular(d.getTitularDocumento(), u.getNombres(), u.getApellidos());
            if (!titularOk) {
                bloqueos.add("El trabajador de la boleta no coincide con el cliente");
            }
        } else {
            alertas.add("No se registró el nombre del trabajador que figura en la boleta");
        }
        BigDecimal declarado = d.getSolicitud().getIngresoDeclarado();
        if (d.getMontoDocumento() != null && d.getMontoDocumento().signum() > 0 && declarado != null) {
            BigDecimal limite = d.getMontoDocumento()
                    .multiply(BigDecimal.ONE.add(toleranciaIngreso.movePointLeft(2)));
            if (declarado.compareTo(limite) > 0) {
                BigDecimal exceso = declarado.subtract(d.getMontoDocumento())
                        .multiply(BigDecimal.valueOf(100))
                        .divide(d.getMontoDocumento(), 0, RoundingMode.HALF_UP);
                alertas.add("El ingreso declarado (S/ " + declarado + ") supera en " + exceso
                        + "% al neto de la boleta (S/ " + d.getMontoDocumento() + ")");
            }
        }
        return new Evaluacion(bloqueos, alertas, null, null, titularOk);
    }

    private Evaluacion evaluarRecibo(DocumentoSolicitud d, Usuario u, String domicilioDeclarado, LocalDate hoy) {
        List<String> bloqueos = new ArrayList<>();
        List<String> alertas = new ArrayList<>();
        if (d.getTipoServicio() == null) {
            bloqueos.add("Indique si el recibo es de luz, agua o gas");
        }
        if (d.getFechaEmision() == null) {
            bloqueos.add("Registre la fecha de emisión del recibo");
        } else if (!ReglasVigencia.esVigente(d.getFechaEmision(), hoy, maxMesesRecibo)) {
            bloqueos.add(d.getFechaEmision().isAfter(hoy)
                    ? "La fecha de emisión del recibo es futura"
                    : "El recibo tiene más de " + maxMesesRecibo + " meses desde su emisión ("
                    + ReglasVigencia.mesesDeAntiguedad(d.getFechaEmision(), hoy) + "): solicite uno actualizado");
        }

        NivelCoincidencia nivel = null;
        Integer similitud = null;
        if (d.getDireccionDocumento() == null || d.getDireccionDocumento().isBlank()) {
            bloqueos.add("Registre la dirección que figura en el recibo");
        } else {
            ComparadorDirecciones.Resultado r = ComparadorDirecciones.comparar(domicilioDeclarado, d.getDireccionDocumento());
            nivel = r.nivel();
            similitud = r.similitud();
            String distrito = d.getSolicitud().getCliente().getDistrito();
            if (distrito != null && !distrito.isBlank() && !NormalizadorTexto.normalizar(d.getDireccionDocumento())
                    .contains(NormalizadorTexto.normalizar(distrito))) {
                alertas.add("El recibo no menciona el distrito declarado (" + distrito + ")");
            }
            if (nivel != NivelCoincidencia.COINCIDE) {
                alertas.add("Dirección " + texto(nivel) + " con el domicilio declarado"
                        + (r.observaciones().isEmpty() ? "" : ": " + String.join("; ", r.observaciones())));
            }
        }

        Boolean titularEsCliente = d.getTitularEsCliente();
        if (titularEsCliente == null && d.getTitularDocumento() != null && !d.getTitularDocumento().isBlank()) {
            titularEsCliente = mismoTitular(d.getTitularDocumento(), u.getNombres(), u.getApellidos());
        }
        if (titularEsCliente == null) {
            alertas.add("No se registró el titular del suministro");
        } else if (!titularEsCliente) {
            if (!permitirTitularTercero) {
                bloqueos.add("La política vigente exige que el recibo esté a nombre del cliente");
            } else if (d.getParentescoTitular() == null || d.getParentescoTitular().isBlank()) {
                bloqueos.add("El recibo está a nombre de otra persona: indique el parentesco o relación con el cliente");
            } else {
                alertas.add("Recibo a nombre de un tercero (" + d.getParentescoTitular() + "): requiere revisión adicional");
            }
        }
        return new Evaluacion(bloqueos, alertas, nivel, similitud, titularEsCliente);
    }

    /** El titular del documento debe tener al menos 2 palabras y todas deben estar en el nombre del cliente. */
    static boolean mismoTitular(String titular, String nombres, String apellidos) {
        Set<String> t = palabras(titular);
        Set<String> c = palabras(nombres + " " + apellidos);
        return t.size() >= 2 && c.containsAll(t);
    }

    private static Set<String> palabras(String s) {
        Set<String> r = new HashSet<>(Arrays.asList(NormalizadorTexto.normalizar(s).split(" ")));
        r.removeAll(CONECTORES);
        r.remove("");
        return r;
    }

    private static String texto(NivelCoincidencia n) {
        return switch (n) {
            case PARCIAL -> "coincide solo parcialmente";
            case NO_COINCIDE -> "no coincide";
            case SIN_DATOS -> "no se pudo comparar";
            case COINCIDE -> "coincide";
        };
    }
}
