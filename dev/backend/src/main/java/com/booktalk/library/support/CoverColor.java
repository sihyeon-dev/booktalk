package com.booktalk.library.support;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.imageio.ImageIO;

/**
 * 표지 이미지에서 책등 색으로 쓸 대표 색을 고른다 (shelf-3d.md 5.2 "책등 색", 9장 8번: 2026-12-03 사용자 결정).
 *
 * <p>이미지를 가로세로 {@value #GRID}칸 격자로 훑어, 비슷한 색(채널마다 8단계)끼리 묶고 가장 무거운 묶음의 평균색을 쓴다.
 * 무게는 채도·밝기가 있을수록 크게 두고, 종이 흰색(아주 밝고 채도 없음)과 그림자(아주 어두움)는 작게 둔다.
 * 그래야 사진 가장자리의 흰 여백이나 책상 그림자보다 표지를 대표하는 색이 뽑힌다. 투명한 픽셀은 세지 않는다.
 *
 * <p>JDK의 ImageIO로 읽으므로 JPEG·PNG만 대표 색을 고른다. WebP는 JDK가 읽지 못해 빈 값이 되고(라이브러리를 더하지 않기로 함,
 * 2026-12-03 사용자 결정), 그때는 부르는 쪽이 기존 팔레트 색(SpineColor)을 쓴다. 3D 사진 등록은 올리기 전에 JPEG로 바꿔 보내므로
 * WebP가 오는 경우는 2D 표지 올리기뿐이다.
 */
public final class CoverColor {

    static final int GRID = 48;
    private static final int LEVEL_SHIFT = 5; // 0~255를 8단계로 묶는다

    private CoverColor() {
    }

    /** 대표 색 "#RRGGBB"(대문자). 이미지를 읽지 못하거나 셀 픽셀이 없으면 빈 값 */
    public static Optional<String> of(byte[] content) {
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(content));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
        if (image == null || image.getWidth() < 1 || image.getHeight() < 1) {
            return Optional.empty();
        }
        return dominant(image);
    }

    static Optional<String> dominant(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        boolean hasAlpha = image.getColorModel().hasAlpha();
        // 묶음 키 → [무게, 무게를 곱한 R·G·B 합]
        Map<Integer, double[]> buckets = new HashMap<>();
        float[] hsb = new float[3];
        for (int gy = 0; gy < GRID; gy++) {
            int y = Math.min(height - 1, (int) ((gy + 0.5) * height / GRID));
            for (int gx = 0; gx < GRID; gx++) {
                int x = Math.min(width - 1, (int) ((gx + 0.5) * width / GRID));
                int argb = image.getRGB(x, y);
                if (hasAlpha && (argb >>> 24) < 128) {
                    continue;
                }
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                Color.RGBtoHSB(r, g, b, hsb);
                double weight = weight(hsb[1], hsb[2]);
                int key = (r >> LEVEL_SHIFT) << 6 | (g >> LEVEL_SHIFT) << 3 | (b >> LEVEL_SHIFT);
                double[] sum = buckets.computeIfAbsent(key, k -> new double[4]);
                sum[0] += weight;
                sum[1] += weight * r;
                sum[2] += weight * g;
                sum[3] += weight * b;
            }
        }
        return buckets.values().stream()
                .max((a, c) -> Double.compare(a[0], c[0]))
                .map(sum -> hex(sum[1] / sum[0], sum[2] / sum[0], sum[3] / sum[0]));
    }

    /** 채도·밝기가 있는 색일수록 무겁게, 종이 흰색과 그림자는 가볍게 */
    private static double weight(float saturation, float brightness) {
        double weight = 1 + 3 * saturation * brightness;
        if (brightness > 0.92f && saturation < 0.10f) {
            weight *= 0.15;
        } else if (brightness < 0.10f) {
            weight *= 0.3;
        }
        return weight;
    }

    private static String hex(double r, double g, double b) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", clamp(r), clamp(g), clamp(b));
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }
}
