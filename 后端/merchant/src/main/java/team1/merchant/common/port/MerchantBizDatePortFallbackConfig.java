package team1.merchant.common.port;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;

/**
 * 营业日端口的兜底实现：返回自然日。
 *
 * <p>shop 模块提供 {@code ShopMerchantBizDatePort} 后本 Bean 自动失效；
 * 兜底只保证模块可独立编译与启动，不参与正式业务。</p>
 */
@Configuration
public class MerchantBizDatePortFallbackConfig {

    @Bean
    @ConditionalOnMissingBean(MerchantBizDatePort.class)
    public MerchantBizDatePort defaultMerchantBizDatePort() {
        return merchantId -> LocalDate.now();
    }
}
