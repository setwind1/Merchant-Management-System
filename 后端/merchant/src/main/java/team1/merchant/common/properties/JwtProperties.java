package team1.merchant.common.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 令牌配置（见 5.6、技术设计 4.4.2）。
 *
 * <p>HS256 对称密钥，单机部署足够；密钥只从环境变量注入，不入代码仓。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    /** 签名密钥，HS256 要求至少 32 字节。 */
    private String secret;

    /** 有效期天数，默认 7 天。 */
    private int expireDays = 7;

    /** 签发者。 */
    private String issuer = "merchant-management-system";
}
