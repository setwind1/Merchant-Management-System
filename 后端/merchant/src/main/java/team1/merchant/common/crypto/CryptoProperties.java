package team1.merchant.common.crypto;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 敏感数据加密配置（技术设计 4.4.3）。
 *
 * <p>手机号、身份证号用 AES-256-GCM，密钥必须 32 字节，只从环境变量注入。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "crypto")
public class CryptoProperties {

    /** AES-256 密钥，32 字节（ASCII 或 Base64 后解码为 32 字节）。 */
    private String aesKey;
}
