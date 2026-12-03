package com.proyecto.prestamos.util.pago;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Código QR genérico (PNG), con ZXing. Se usa para mostrar, en la pantalla de pago,
 * un QR de referencia con los datos del cobro (SIMULADO: no es un QR real de Yape).
 */
public final class GeneradorQr {

    private GeneradorQr() {
    }

    public static byte[] generarPng(String contenido, int ladoPx) {
        try {
            Map<EncodeHintType, Object> opciones = Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN, 1);
            BitMatrix matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, ladoPx, ladoPx, opciones);
            java.awt.image.BufferedImage imagen = new java.awt.image.BufferedImage(
                    matriz.getWidth(), matriz.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < matriz.getWidth(); x++) {
                for (int y = 0; y < matriz.getHeight(); y++) {
                    imagen.setRGB(x, y, matriz.get(x, y) ? 0x0C2135 : 0xFFFFFF);
                }
            }
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            ImageIO.write(imagen, "PNG", salida);
            return salida.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("No se pudo generar el código QR", e);
        }
    }
}
