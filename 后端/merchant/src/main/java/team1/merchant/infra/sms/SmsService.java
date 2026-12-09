package team1.merchant.infra.sms;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import team1.merchant.common.error.ErrorCode;
import team1.merchant.common.exception.BizException;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.regex.Pattern;

/**
 * 短信验证码服务：生成、发送、校验、频控（技术设计 8.3、11.6）。
 *
 * <p>频控三档：同手机号 1 分钟 1 次、1 小时 5 次、1 天 10 次，用 Redis 计数键实现；
 * Redis 不可用时计数返回 0，按“未计数”放行（10.3 降级口径）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODE_SEPARATOR = ":";

    /** 频控窗口：TTL 秒数、窗口标识、上限，顺序必须从小到大。 */
    private static final int[] WINDOW_SECONDS = {60, 3600, 86400};
    private static final String[] WINDOW_LABELS = {"1m", "1h", "1d"};
    private static final int[] WINDOW_LIMITS = {1, 5, 10};

    private final RedisService redisService;
    private final SmsSender smsSender;
    private final SmsProperties smsProperties;

    /**
     * 发送验证码：先频控，再生成（Mock 模式用固定码），最后落 Redis 并发送。
     */
    public void sendCode(String phone, SmsScene scene) {
        validatePhone(phone);
        checkFrequency(phone, scene);

        String code = smsProperties.isMockEnabled() ? smsProperties.getMockCode() : randomCode();
        redisService.set(RedisKeys.smsCode(phone), scene.name() + CODE_SEPARATOR + code,
                smsProperties.getCodeExpire());
        smsSender.send(phone, "【商户管理系统】验证码 " + code + "，"
                + smsProperties.getCodeExpire().toMinutes() + " 分钟内有效。");
    }

    /**
     * 校验验证码：Mock 模式直接比对固定码，否则比对 Redis 中“场景:验证码”。
     */
    public void verify(String phone, SmsScene scene, String code) {
        validatePhone(phone);
        if (!StringUtils.hasText(code)) {
            throw new BizException(ErrorCode.SMS_CODE_INVALID);
        }
        if (smsProperties.isMockEnabled() && smsProperties.getMockCode().equals(code)) {
            return;
        }
        String stored = redisService.getString(RedisKeys.smsCode(phone));
        String expected = scene.name() + CODE_SEPARATOR + code.trim();
        if (stored == null || !stored.equals(expected)) {
            throw new BizException(ErrorCode.SMS_CODE_INVALID);
        }
    }

    /**
     * 校验通过后立即作废，避免同一个码重复使用。
     */
    public void consumeCode(String phone) {
        redisService.delete(RedisKeys.smsCode(phone));
    }

    private void checkFrequency(String phone, SmsScene scene) {
        for (int i = 0; i < WINDOW_SECONDS.length; i++) {
            String key = RedisKeys.smsLimit(scene.name(), phone, WINDOW_LABELS[i]);
            long count = redisService.increment(key, 1L, Duration.ofSeconds(WINDOW_SECONDS[i]));
            // 0 表示 Redis 不可用、未计数，放行
            if (count > WINDOW_LIMITS[i]) {
                throw new BizException(ErrorCode.TOO_FREQUENT, "验证码发送过于频繁，请稍后再试");
            }
        }
    }

    private void validatePhone(String phone) {
        if (!StringUtils.hasText(phone) || !PHONE_PATTERN.matcher(phone).matches()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "手机号格式不正确");
        }
    }

    private String randomCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
