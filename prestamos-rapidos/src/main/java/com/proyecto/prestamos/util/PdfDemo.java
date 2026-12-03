package com.proyecto.prestamos.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Genera PDFs sencillos de una página (sin librerías externas) para los documentos
 * de DEMOSTRACIÓN del entorno académico. Todos llevan la leyenda "DOCUMENTO FICTICIO".
 */
public final class PdfDemo {

    private static final Charset WIN_ANSI = Charset.forName("windows-1252");

    private PdfDemo() {
    }

    /**
     * @param titulo    texto grande de la cabecera
     * @param emisor    línea pequeña bajo el título (empresa ficticia)
     * @param filas     pares {etiqueta, valor}
     * @param nota      texto al pie del cuadro
     */
    public static byte[] generar(String titulo, String emisor, List<String[]> filas, String nota) {
        return generar(titulo, emisor, "DOCUMENTO FICTICIO - GENERADO SOLO PARA FINES ACADÉMICOS", filas, nota);
    }

    /** Igual que generar(...), con el texto del recuadro de aviso personalizado. */
    public static byte[] generar(String titulo, String emisor, String aviso, List<String[]> filas, String nota) {
        StringBuilder c = new StringBuilder();
        // Cabecera azul
        c.append("0.047 0.129 0.208 rg 0 762 595 80 re f\n");
        texto(c, "F2", 18, 1, 1, 1, 40, 808, titulo);
        texto(c, "F1", 10, 0.8, 0.85, 0.9, 40, 786, emisor);
        // Aviso
        c.append("0.996 0.949 0.949 rg 40 712 515 30 re f\n");
        texto(c, "F2", 10, 0.75, 0.1, 0.1, 52, 723, aviso);
        // Filas
        double y = 680;
        for (String[] fila : filas) {
            texto(c, "F2", 10, 0.3, 0.33, 0.4, 40, y, fila[0]);
            texto(c, "F1", 11, 0.05, 0.1, 0.15, 230, y, fila[1]);
            c.append("0.88 0.9 0.93 RG 0.5 w 40 ").append(fmt(y - 8)).append(" m 555 ")
                    .append(fmt(y - 8)).append(" l S\n");
            y -= 26;
        }
        if (nota != null) {
            texto(c, "F1", 9, 0.4, 0.45, 0.5, 40, y - 10, nota);
        }
        texto(c, "F1", 8, 0.55, 0.58, 0.62, 40, 40,
                "Plataforma web de préstamos rápidos - Proyecto académico UTP. No tiene validez legal.");
        return ensamblar(c.toString().getBytes(WIN_ANSI));
    }

    /**
     * Documento con filas de datos y, debajo, un encabezado y párrafos numerados (con salto de línea automático).
     */
    public static byte[] generarConParrafos(String titulo, String emisor, String aviso, List<String[]> filas,
                                            String encabezado, List<String> parrafos, String nota) {
        StringBuilder c = new StringBuilder();
        c.append("0.047 0.129 0.208 rg 0 762 595 80 re f\n");
        texto(c, "F2", 18, 1, 1, 1, 40, 808, titulo);
        texto(c, "F1", 10, 0.8, 0.85, 0.9, 40, 786, emisor);
        c.append("0.996 0.949 0.949 rg 40 712 515 30 re f\n");
        texto(c, "F2", 10, 0.75, 0.1, 0.1, 52, 723, aviso);
        double y = 684;
        for (String[] fila : filas) {
            texto(c, "F2", 10, 0.3, 0.33, 0.4, 40, y, fila[0]);
            texto(c, "F1", 11, 0.05, 0.1, 0.15, 200, y, fila[1]);
            y -= 20;
        }
        y -= 12;
        texto(c, "F2", 11, 0.05, 0.1, 0.15, 40, y, encabezado);
        y -= 22;
        int numero = 1;
        for (String parrafo : parrafos) {
            boolean primera = true;
            for (String linea : partir(parrafo, 88)) {
                if (primera) {
                    texto(c, "F2", 10, 0.05, 0.1, 0.15, 40, y, numero + ".");
                }
                texto(c, "F1", 10, 0.05, 0.1, 0.15, 58, y, linea);
                primera = false;
                y -= 14;
            }
            y -= 6;
            numero++;
        }
        if (nota != null) {
            texto(c, "F1", 9, 0.4, 0.45, 0.5, 40, y - 8, nota);
        }
        texto(c, "F1", 8, 0.55, 0.58, 0.62, 40, 40,
                "Plataforma web de préstamos rápidos - Proyecto académico UTP. No tiene validez legal.");
        return ensamblar(c.toString().getBytes(WIN_ANSI));
    }

    /** Parte un texto en líneas de como máximo "ancho" caracteres, sin cortar palabras. */
    static List<String> partir(String texto, int ancho) {
        List<String> lineas = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String palabra : texto.split(" ")) {
            if (actual.length() > 0 && actual.length() + 1 + palabra.length() > ancho) {
                lineas.add(actual.toString());
                actual = new StringBuilder();
            }
            if (actual.length() > 0) {
                actual.append(' ');
            }
            actual.append(palabra);
        }
        if (actual.length() > 0) {
            lineas.add(actual.toString());
        }
        return lineas;
    }

    private static void texto(StringBuilder c, String fuente, int tam, double r, double g, double b,
                              double x, double y, String s) {
        c.append("BT /").append(fuente).append(' ').append(tam).append(" Tf ")
                .append(fmt(r)).append(' ').append(fmt(g)).append(' ').append(fmt(b)).append(" rg ")
                .append(fmt(x)).append(' ').append(fmt(y)).append(" Td (").append(escapar(s)).append(") Tj ET\n");
    }

    private static String escapar(String s) {
        String limpio = s == null ? "" : s;
        StringBuilder r = new StringBuilder();
        for (char ch : limpio.toCharArray()) {
            if (ch == '(' || ch == ')' || ch == '\\') {
                r.append('\\');
            }
            r.append(WIN_ANSI.newEncoder().canEncode(ch) ? ch : '?');
        }
        return r.toString();
    }

    private static String fmt(double v) {
        return (v == Math.rint(v)) ? String.valueOf((long) v) : String.format(java.util.Locale.ROOT, "%.3f", v);
    }

    private static byte[] ensamblar(byte[] contenido) {
        List<byte[]> objetos = new ArrayList<>();
        objetos.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        objetos.add(ascii("<< /Type /Pages /Kids [3 0 R] /Count 1 >>"));
        objetos.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                + "/Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>"));
        objetos.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
        objetos.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        stream.writeBytes(ascii("<< /Length " + contenido.length + " >>\nstream\n"));
        stream.writeBytes(contenido);
        stream.writeBytes(ascii("\nendstream"));
        objetos.add(stream.toByteArray());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(ascii("%PDF-1.4\n"));
        out.writeBytes(new byte[]{'%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n'});
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objetos.size(); i++) {
            offsets.add(out.size());
            out.writeBytes(ascii((i + 1) + " 0 obj\n"));
            out.writeBytes(objetos.get(i));
            out.writeBytes(ascii("\nendobj\n"));
        }
        int xref = out.size();
        StringBuilder x = new StringBuilder("xref\n0 " + (objetos.size() + 1) + "\n0000000000 65535 f \n");
        for (int off : offsets) {
            x.append(String.format("%010d 00000 n \n", off));
        }
        x.append("trailer\n<< /Size ").append(objetos.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xref).append("\n%%EOF\n");
        out.writeBytes(ascii(x.toString()));
        return out.toByteArray();
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}
