package team1.merchant.infra.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Mock 短信通道：不真正发送，只把内容打进日志（含验证码），便于本地联调与答辩演示。
 *
 * <p>日志里出现明文验证码在演示环境可接受，生产环境必须关闭并接入真实通道。</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "sms", name = "mock-enabled", havingValue = "true", matchIfMissing = true)
public class MockSmsSender implements SmsSender {

    public MockSmsSender() {
        log.warn("当前使用 Mock 短信（sms.mock-enabled=true），验证码只输出到日志，生产必须关闭");
    }

    @Override
    public void send(String phone, String content) {
        log.info("[MockSms] phone={} content={}", phone, content);
    }
}
