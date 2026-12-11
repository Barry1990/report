package com.baoqi.report.export;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

/**
 * 二维码与条形码生成服务（基于 ZXing）。
 */
public class BarcodeService {

    public byte[] generatePng(String content, String type, int width, int height) {
        if (content == null || content.isBlank()) {
            return new byte[0];
        }
        BarcodeFormat format = switch (type == null ? "QRCODE" : type.toUpperCase()) {
            case "CODE128" -> BarcodeFormat.CODE_128;
            case "EAN13" -> BarcodeFormat.EAN_13;
            default -> BarcodeFormat.QR_CODE;
        };
        int w = width > 0 ? width : (format == BarcodeFormat.QR_CODE ? 120 : 200);
        int h = height > 0 ? height : (format == BarcodeFormat.QR_CODE ? 120 : 60);
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new MultiFormatWriter().encode(content, format, w, h, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("条码/二维码生成失败: " + e.getMessage(), e);
        }
    }
}
