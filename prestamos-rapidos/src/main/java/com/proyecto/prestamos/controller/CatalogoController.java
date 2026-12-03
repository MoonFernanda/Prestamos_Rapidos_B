package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.service.PoliticaCredito;
import com.proyecto.prestamos.util.DeclaracionJurada;
import com.proyecto.prestamos.util.FuncionesPorRol;
import com.proyecto.prestamos.util.peru.CciPeru;
import com.proyecto.prestamos.util.peru.UbicacionPeru;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Catálogos PÚBLICOS: listas del Perú, condiciones del préstamo, funciones por rol y texto de la declaración jurada. */
@RestController
@RequestMapping("/api/catalogos")
@RequiredArgsConstructor
public class CatalogoController {

    private final PoliticaCredito politica;
    private final com.proyecto.prestamos.service.SolicitudService solicitudService;

    @Value("${app.prestamo.plazo-minimo}")
    private int plazoMinimo;

    @Value("${app.prestamo.plazo-maximo}")
    private int plazoMaximo;

    public record EntidadDto(String codigo, String nombre) {
    }

    /** Condiciones públicas del préstamo: no contienen datos de ninguna persona. */
    public record PoliticaDto(BigDecimal montoMinimo, BigDecimal montoMaximo, int plazoMinimo, int plazoMaximo,
                              List<PoliticaCredito.Tramo> topePorIngreso,
                              BigDecimal comiteMontoMinimo, BigDecimal comiteMontoMaximo,
                              BigDecimal aprobacionAutomaticaMontoMaximo, BigDecimal aprobacionAutomaticaIngresoMinimo,
                              boolean rechazoAutomaticoRiesgoAlto,
                              List<TipoIngresoDto> tiposIngreso, BigDecimal avalFraccion) {
    }

    /** Tipos de ingreso y la porción del ingreso declarado que la política reconoce. */
    public record TipoIngresoDto(String codigo, String descripcion, BigDecimal factor) {
    }

    public record DeclaracionDto(String version, String encabezado, List<String> clausulas) {
    }

    @GetMapping("/peru")
    public Map<String, Object> peru() {
        List<EntidadDto> entidades = CciPeru.ENTIDADES.entrySet().stream()
                .map(e -> new EntidadDto(e.getKey(), e.getValue())).toList();
        return Map.of("pais", UbicacionPeru.PAIS, "moneda", CciPeru.MONEDA,
                "departamentos", UbicacionPeru.DEPARTAMENTOS, "entidadesCci", entidades);
    }

    /** Tope según el sueldo, rango del comité y reglas automáticas. */
    @GetMapping("/politica-credito")
    public PoliticaDto politicaCredito() {
        return new PoliticaDto(politica.getMontoMinimo(), politica.getMontoMaximo(), plazoMinimo, plazoMaximo,
                politica.getTramos(), politica.getComiteMontoMinimo(), politica.getComiteMontoMaximo(),
                politica.getAutoMontoMaximo(), politica.getAutoIngresoMinimo(), politica.rechazoAutomaticoRiesgoAlto(),
                java.util.Arrays.stream(com.proyecto.prestamos.entity.enums.TipoIngreso.values())
                        .map(t -> new TipoIngresoDto(t.name(), t.getDescripcion(), t.getFactor())).toList(),
                politica.getAvalFraccion());
    }

    /** Simulador público: monto + plazo (+ ingreso opcional) -> cuotas, intereses, total y cronograma. */
    @GetMapping("/simulacion")
    public com.proyecto.prestamos.dto.SimulacionDto simulacion(
            @org.springframework.web.bind.annotation.RequestParam BigDecimal monto,
            @org.springframework.web.bind.annotation.RequestParam int plazo,
            @org.springframework.web.bind.annotation.RequestParam(required = false) BigDecimal ingreso) {
        return solicitudService.simularPublico(monto, plazo, ingreso);
    }

    /** Funcionalidades de cada rol. */
    @GetMapping("/roles")
    public List<FuncionesPorRol.RolFunciones> roles() {
        return FuncionesPorRol.ROLES;
    }

    /** Texto vigente de la declaración jurada que acepta el cliente. */
    @GetMapping("/declaracion-jurada")
    public DeclaracionDto declaracionJurada() {
        return new DeclaracionDto(DeclaracionJurada.VERSION, DeclaracionJurada.ENCABEZADO, DeclaracionJurada.CLAUSULAS);
    }
}
