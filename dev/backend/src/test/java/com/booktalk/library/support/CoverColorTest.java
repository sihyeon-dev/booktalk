package com.booktalk.library.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** 표지 이미지에서 책등 색을 고르는 규칙 (shelf-3d.md 5.2 "책등 색") */
class CoverColorTest {

    private static final Color RED = new Color(0x9B, 0x1C, 0x2C);

    @Test
    void 흰_여백이_넓어도_표지를_대표하는_색을_고른다() throws IOException {
        // 사진 둘레가 흰 여백(전체의 절반 이상)이고 가운데에 진한 빨강 표지, 작은 밝은 제목 띠
        BufferedImage image = cover(Color.WHITE, RED, new Color(0xF2, 0xE6, 0xC9));

        assertThat(CoverColor.of(png(image))).contains("#9B1C2C");
    }

    @Test
    void JPEG는_손실이_있어도_같은_색_계열을_고른다() throws IOException {
        BufferedImage image = cover(Color.WHITE, new Color(0x1F, 0x3A, 0x8A), Color.WHITE);

        String hex = CoverColor.of(jpeg(image)).orElseThrow();
        Color picked = Color.decode(hex);
        assertThat(picked.getBlue()).isGreaterThan(picked.getRed() + 60).isGreaterThan(picked.getGreen() + 40);
    }

    @Test
    void WebP도_읽는다() throws IOException {
        // 브라우저 canvas로 만든 무손실 WebP: 흰 여백 + 빨강(#9B1C2C) 표지 + 밝은 제목 띠
        try (InputStream in = getClass().getResourceAsStream("/covers/red-cover.webp")) {
            assertThat(CoverColor.of(in.readAllBytes())).contains("#9B1C2C");
        }
    }

    @Test
    void 투명한_픽셀은_세지_않는다() throws IOException {
        BufferedImage image = new BufferedImage(40, 60, BufferedImage.TYPE_INT_ARGB); // 처음엔 모두 투명
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0x2F, 0x5D, 0x50));
        g.fillRect(10, 15, 20, 30);
        g.dispose();

        assertThat(CoverColor.of(png(image))).contains("#2F5D50");
    }

    @Test
    void 이미지로_읽을_수_없으면_빈_값이다() {
        byte[] fakePng = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

        assertThat(CoverColor.of(fakePng)).isEmpty();
        assertThat(CoverColor.of(new byte[0])).isEmpty();
    }

    /** 60×90 사진: 바탕(여백), 가운데 표지, 표지 위 작은 제목 띠 */
    static BufferedImage cover(Color margin, Color body, Color band) {
        BufferedImage image = new BufferedImage(60, 90, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(margin);
        g.fillRect(0, 0, 60, 90);
        g.setColor(body);
        g.fillRect(12, 10, 36, 70);
        g.setColor(band);
        g.fillRect(18, 30, 24, 8);
        g.dispose();
        return image;
    }

    static byte[] png(BufferedImage image) throws IOException {
        return write(image, "png");
    }

    static byte[] jpeg(BufferedImage image) throws IOException {
        return write(image, "jpg");
    }

    private static byte[] write(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }
}
