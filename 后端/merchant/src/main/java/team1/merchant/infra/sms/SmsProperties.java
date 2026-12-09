package team1.merchant.infra.sms;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 短信配置（技术设计 8.3）。
 *
 * <p>毕设没有真实短信通道，{@code mock-enabled} 默认 true：验证码取固定值并在日志里输出，
 * 与功能规格 6.6“演示环境可使用固定验证码”一致。接入阿里云 / 腾讯云时实现
 * {@link SmsSender} 并把开关置 false。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "sms")
public class SmsProperties {

    /** 是否使用 Mock 短信（固定验证码 + 日志输出）。 */
    private boolean mockEnabled = true;

    /** Mock 模式下的固定验证码。 */
    private String mockCode = "123456";

    /** 验证码有效期，默认 5 分钟。 */
    private Duration codeExpire = Duration.ofMinutes(5);
}
