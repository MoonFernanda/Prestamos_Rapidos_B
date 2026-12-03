package com.proyecto.prestamos.util;

import java.util.List;

/**
 * Texto de la declaración jurada que el cliente acepta al enviar una solicitud.
 * VERSION identifica el texto exacto que se aceptó: si el texto cambia, debe cambiar la versión.
 */
public final class DeclaracionJurada {

    public static final String VERSION = "2026-11";

    public static final String ENCABEZADO =
            "Declaro bajo juramento, con carácter de declaración jurada, que:";

    public static final List<String> CLAUSULAS = List.of(
            "Los datos personales, laborales y de ingresos que consigné en esta solicitud son verdaderos y están vigentes.",
            "La boleta de pago y el recibo de servicio que adjunté son auténticos, me corresponden y no han sido alterados.",
            "El domicilio que declaré es mi domicilio actual en el Perú.",
            "La cuenta bancaria que registré para el desembolso está a mi nombre y es en soles.",
            "El dinero solicitado tiene un destino lícito y no actúo en nombre ni por encargo de terceros.",
            "Autorizo a verificar esta información y a consultar mi historial crediticio, conforme a la Ley N.° 29733.",
            "Conozco que la falsedad de esta declaración puede causar el rechazo o la cancelación del préstamo "
                    + "y las responsabilidades civiles y penales que establece la ley.");

    private DeclaracionJurada() {
    }
}
