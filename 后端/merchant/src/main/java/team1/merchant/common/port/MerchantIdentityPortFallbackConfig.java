package team1.merchant.common.port;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 商家档案端口的兜底实现。
 *
 * <p>第 2 步只做 auth + account，此时还没有 shop 模块；为避免“未实现端口导致启动失败”，
 * 这里提供一个返回 {@code null} 的空实现。第 3 步 shop 模块提供
 * {@code ShopMerchantIdentityPort} 后，本 Bean 自动失效。</p>
 *
 * <p>空实现的效果：登录时只得到 USER 身份，切换商家身份报“该身份不可用”，
 * 与“账号还没有商家档案”的业务语义一致。</p>
 */
@Configuration
public class MerchantIdentityPortFallbackConfig {

    @Bean
    @ConditionalOnMissingBean(MerchantIdentityPort.class)
    public MerchantIdentityPort emptyMerchantIdentityPort() {
        return accountId -> null;
    }
}
