package team1.merchant.common.port;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 队列端口兜底实现：order 模块未提供实现时返回 0，保证商家浏览可独立启动。
 */
@Configuration
public class MerchantQueuePortFallbackConfig {

    @Bean
    @ConditionalOnMissingBean(MerchantQueuePort.class)
    public MerchantQueuePort emptyMerchantQueuePort() {
        return merchantId -> new MerchantQueuePort.QueueSnapshot(0, 0, null);
    }
}
