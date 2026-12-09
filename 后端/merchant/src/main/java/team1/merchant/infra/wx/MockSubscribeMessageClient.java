package team1.merchant.infra.wx;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Mock 订阅消息通道：只打日志，返回成功。
 *
 * <p>用于开发与答辩演示；生产环境应关闭 {@code wx.mock-enabled} 并提供真实实现。</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "wx", name = "mock-enabled", havingValue = "true", matchIfMissing = true)
public class MockSubscribeMessageClient implements SubscribeMessageClient {

    public MockSubscribeMessageClient() {
        log.warn("当前使用 Mock 订阅消息通道，仅限开发与演示环境");
    }

    @Override
    public boolean send(Long accountId, String templateType, String pagePath, Map<String, Object> params) {
        log.info("[MockSubscribe] accountId={} template={} page={} params={}",
                accountId, templateType, pagePath, params);
        return true;
    }
}
