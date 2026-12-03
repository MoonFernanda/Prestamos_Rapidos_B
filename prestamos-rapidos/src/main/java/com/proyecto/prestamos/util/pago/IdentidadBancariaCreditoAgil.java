package com.proyecto.prestamos.util.pago;

/**
 * Identidad bancaria de "Crédito Ágil" para RECIBIR el pago de cuotas (cobro, no desembolso).
 * Todos los datos son FICTICIOS, de uso exclusivamente académico. El CCI usa la entidad 002 (BCP)
 * del catálogo del BCRP para que sea reconocible por CciPeru.entidad(...).
 */
public final class IdentidadBancariaCreditoAgil {

    public static final String RAZON_SOCIAL = "Crédito Ágil S.A.C. (ficticia)";
    public static final String RUC = "20600000001";

    /** Entidad 002 = BCP (catálogo BCRP), cuenta y dígitos de control ficticios. */
    public static final String CCI = "00219100000000999011";
    public static final String NUMERO_CUENTA = "191-0099901-1-99";

    public static final String YAPE_CELULAR = "987 654 321";
    public static final String YAPE_TITULAR = "CREDITO AGIL SAC";

    private IdentidadBancariaCreditoAgil() {
    }
}
