package team1.merchant.infra.wx;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Mock 微信登录（开发 / 答辩演示，{@code wx.mock-enabled=true} 时生效）。
 *
 * <p>同一个 code 恒定映射到同一个 openid（{@code mock_ + sha256(code) 前 24 位}），
 * 因此测试时用固定 code 就能稳定复现同一个账号；多个 code 可模拟多个用户。
 * 启动时会打一条警告，提醒生产必须关闭。</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "wx", name = "mock-enabled", havingValue = "true", matchIfMissing = true)
public class MockWxMiniAppClient implements WxMiniAppClient {

    private static final String OPENID_PREFIX = "mock_";
    private static final int HASH_LENGTH = 24;

    public MockWxMiniAppClient() {
        log.warn("当前使用 Mock 微信登录（wx.mock-enabled=true），仅限开发与演示环境，生产必须关闭");
    }

    @Override
    public WxSession code2Session(String code) {
        return new WxSession(OPENID_PREFIX + hash(code), null, null);
    }

    private String hash(String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(code.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes).substring(0, HASH_LENGTH);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK 不支持 SHA-256", e);
        }
    }
}
