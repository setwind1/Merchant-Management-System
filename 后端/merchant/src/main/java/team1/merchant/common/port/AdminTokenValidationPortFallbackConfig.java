package team1.merchant.common.port;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 管理端令牌有效性端口的兜底实现。
 *
 * <p>与 {@link MerchantIdentityPortFallbackConfig} 不同，这里必须“默认拒绝”：
 * 端口未实现时如果把管理端令牌判为有效，停用/改密机制就形同虚设。</p>
 */
@Configuration
public class AdminTokenValidationPortFallbackConfig {

    @Bean
    @ConditionalOnMissingBean(AdminTokenValidationPort.class)
    public AdminTokenValidationPort denyAllAdminTokenValidationPort() {
        return (adminId, tokenVersion) -> false;
    }
}
