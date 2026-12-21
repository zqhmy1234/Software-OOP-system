package com.rc.service.impl;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import com.rc.common.BusinessException;
import com.rc.domain.entity.RsmPatrolPoint;
import com.rc.service.PatrolPointService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 巡查点二维码（PNG）。
 *
 * <p>服务端生成，不依赖任何前端库或 CDN，离线也能打印。</p>
 */
@RestController
@RequestMapping("/api/mp")
public class QrCodeController {

    private final PatrolPointService pointService;

    public QrCodeController(PatrolPointService pointService) {
        this.pointService = pointService;
    }

    @GetMapping(value = "/patrol/points/{id}/qrcode", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize("hasAuthority('point:look')")
    public ResponseEntity<byte[]> qrcode(@PathVariable("id") Long id) {
        RsmPatrolPoint point = pointService.getRequired(id);
        String content = pointService.qrUrlOf(point);
        try {
            return ResponseEntity.ok()
                    .contentType(MediaType.IMAGE_PNG)
                    .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
                    .body(encode(content, 320));
        } catch (Exception e) {
            throw BusinessException.badRequest("二维码生成失败：" + e.getMessage());
        }
    }

    private byte[] encode(String content, int size) throws Exception {
        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size,
                Map.of(EncodeHintType.CHARACTER_SET, "UTF-8", EncodeHintType.MARGIN, 1));
        BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < matrix.getWidth(); x++) {
            for (int y = 0; y < matrix.getHeight(); y++) {
                image.setRGB(x, y, matrix.get(x, y) ? 0x111111 : 0xFFFFFF);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (IOException e) {
            throw new IllegalStateException("写入二维码失败", e);
        }
        return out.toByteArray();
    }
}
