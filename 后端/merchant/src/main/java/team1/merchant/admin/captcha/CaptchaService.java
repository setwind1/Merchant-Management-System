package team1.merchant.admin.captcha;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/**
 * 管理端图形验证码（5.1、11.6）。
 *
 * <p>答案存 Redis（2 分钟、一次性），图片以 base64 返回，前端直接放到 {@code <img>}。
 * 无状态、不落库，多实例时也一致。</p>
 */
@Service
@RequiredArgsConstructor
public class CaptchaService {

    private static final String CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int WIDTH = 120;
    private static final int HEIGHT = 40;
    private static final int LENGTH = 4;
    private static final Duration TTL = Duration.ofMinutes(2);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String IMAGE_PREFIX = "data:image/png;base64,";

    private final RedisService redisService;

    public CaptchaView generate() {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            code.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        String captchaId = UUID.randomUUID().toString().replace("-", "");
        redisService.set(RedisKeys.captcha(captchaId), code.toString(), TTL);
        return new CaptchaView(captchaId, render(code.toString()));
    }

    /**
     * 校验并立即作废（一次性），不区分“不存在”与“错误”。
     */
    public void verify(String captchaId, String captchaCode) {
        if (!StringUtils.hasText(captchaId) || !StringUtils.hasText(captchaCode)) {
            throw new BizException(ErrorCode.CAPTCHA_INVALID);
        }
        String expected = redisService.getString(RedisKeys.captcha(captchaId));
        redisService.delete(RedisKeys.captcha(captchaId));
        if (expected == null || !expected.equalsIgnoreCase(captchaCode.trim())) {
            throw new BizException(ErrorCode.CAPTCHA_INVALID);
        }
    }

    private String render(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(new Color(246, 247, 249));
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            for (int i = 0; i < 6; i++) {
                graphics.setColor(randomColor());
                graphics.drawLine(RANDOM.nextInt(WIDTH), RANDOM.nextInt(HEIGHT),
                        RANDOM.nextInt(WIDTH), RANDOM.nextInt(HEIGHT));
            }
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
            for (int i = 0; i < code.length(); i++) {
                graphics.setColor(randomColor());
                graphics.drawString(String.valueOf(code.charAt(i)), 12 + i * 26, 28 + RANDOM.nextInt(8));
            }
        } finally {
            graphics.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return IMAGE_PREFIX + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new BizException(ErrorCode.SYSTEM_BUSY, "验证码生成失败");
        }
    }

    private Color randomColor() {
        return new Color(40 + RANDOM.nextInt(120), 40 + RANDOM.nextInt(120), 40 + RANDOM.nextInt(120));
    }

    /**
     * 验证码视图。
     */
    public record CaptchaView(String captchaId, String image) {
    }
}
