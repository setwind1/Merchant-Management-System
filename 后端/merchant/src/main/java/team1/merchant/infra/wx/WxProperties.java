package team1.merchant.infra.wx;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 微信小程序配置（技术设计 8.1）。
 *
 * <p>{@code mock-enabled} 默认 true：毕设没有真实 AppID 时用 Mock 登录（同一个 code 恒定映射到
 * 同一个 openid），便于演示与自测。生产环境必须置为 false，否则任何人都能伪造 openid。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "wx")
public class WxProperties {

    /** 小程序 AppID。 */
    private String appid;

    /** 小程序 AppSecret，只放环境变量。 */
    private String secret;

    /** code2session 接口地址。 */
    private String jscode2sessionUrl = "https://api.weixin.qq.com/sns/jscode2session";

    /** 是否使用 Mock 登录（开发/演示）。 */
    private boolean mockEnabled = true;

    private Duration connectTimeout = Duration.ofSeconds(3);

    private Duration readTimeout = Duration.ofSeconds(5);
}
