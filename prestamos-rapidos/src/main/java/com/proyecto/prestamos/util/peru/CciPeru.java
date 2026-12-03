package com.proyecto.prestamos.util.peru;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Código de Cuenta Interbancario (CCI) del Perú: 20 dígitos =
 * entidad (3) + oficina (3) + número de cuenta (12) + 2 dígitos de control.
 * <p>
 * Las entidades salen de la "Lista de códigos de entidades" del BCRP (solo entidades que llevan
 * cuentas de clientes: bancos, financieras, cajas y cooperativas; se excluyen CCE, CAVALI y marcas
 * de tarjetas). Los dígitos de control NO se recalculan: la fórmula no está publicada por el BCRP,
 * y en producción la confirma la CCE al procesar la transferencia.
 */
public final class CciPeru {

    public static final String MONEDA = "PEN";

    /** Código de entidad (3 dígitos del CCI) -> nombre. Fuente: BCRP, lista de códigos de entidades. */
    public static final Map<String, String> ENTIDADES;

    static {
        Map<String, String> m = new TreeMap<>();
        m.put("002", "BCP");
        m.put("003", "Interbank");
        m.put("007", "Citibank");
        m.put("009", "Scotiabank");
        m.put("011", "BBVA");
        m.put("018", "Banco de la Nación");
        m.put("023", "Banco de Comercio");
        m.put("035", "Banco Pichincha");
        m.put("038", "BanBif");
        m.put("043", "Financiera Santander Consumer");
        m.put("049", "Mibanco");
        m.put("053", "Banco GNB");
        m.put("054", "Banco Falabella");
        m.put("055", "Banco Ripley");
        m.put("056", "Banco Santander");
        m.put("058", "Alfin Banco");
        m.put("059", "CAT (ex Cencosud)");
        m.put("060", "ICBC");
        m.put("062", "Bank of China");
        m.put("063", "Banco BCI");
        m.put("080", "SURGIR");
        m.put("091", "Banco Compartamos");
        m.put("093", "Financiera Qapaq");
        m.put("094", "Financiera OH!");
        m.put("096", "Financiera Efectiva");
        m.put("097", "Mitsui Auto Finance");
        m.put("098", "Financiera Proempresa");
        m.put("099", "Financiera Confianza");
        m.put("800", "Caja Metropolitana");
        m.put("801", "Caja Piura");
        m.put("802", "Caja Trujillo");
        m.put("803", "Caja Arequipa");
        m.put("806", "Caja Cusco");
        m.put("807", "Caja Del Santa");
        m.put("808", "Caja Huancayo");
        m.put("809", "Caja Ica");
        m.put("810", "Caja Paita");
        m.put("811", "Caja Maynas");
        m.put("813", "Caja Tacna");
        m.put("849", "CRAC Los Andes");
        m.put("850", "CRAC Prymera");
        m.put("852", "CRAC Incasur");
        m.put("853", "CRAC Del Centro");
        m.put("910", "COOPAC Abaco");
        m.put("911", "COOPAC Pacífico");
        ENTIDADES = java.util.Collections.unmodifiableMap(m);
    }

    private CciPeru() {
    }

    /** Quita espacios y guiones: "002-191-001234567890-12" -> "00219100123456789012". */
    public static String normalizar(String cci) {
        return cci == null ? "" : cci.replaceAll("[\\s-]", "");
    }

    /** Motivo por el que el CCI no es válido, o vacío si es válido. */
    public static Optional<String> error(String cci) {
        String c = normalizar(cci);
        if (!c.matches("\\d{20}")) {
            return Optional.of("El CCI debe tener exactamente 20 dígitos");
        }
        if (!ENTIDADES.containsKey(c.substring(0, 3))) {
            return Optional.of("El código de entidad " + c.substring(0, 3) + " no corresponde a una entidad financiera peruana");
        }
        if (c.substring(6, 18).chars().allMatch(ch -> ch == '0')) {
            return Optional.of("El número de cuenta del CCI no es válido");
        }
        return Optional.empty();
    }

    public static boolean esValido(String cci) {
        return error(cci).isEmpty();
    }

    public static Optional<String> entidad(String cci) {
        String c = normalizar(cci);
        return c.length() >= 3 ? Optional.ofNullable(ENTIDADES.get(c.substring(0, 3))) : Optional.empty();
    }

    /** "00219100123456789012" -> "002-***-********7890-**" (nunca se muestra el CCI completo). */
    public static String enmascarar(String cci) {
        String c = normalizar(cci);
        if (c.length() != 20) {
            return "****";
        }
        return c.substring(0, 3) + "-***-********" + c.substring(14, 18) + "-**";
    }
}
