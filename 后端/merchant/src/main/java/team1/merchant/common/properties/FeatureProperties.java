package team1.merchant.common.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 降级开关（见 10.3）。
 *
 * <p>Redis 不可用时关闭缓存与限流，幂等退化为数据库唯一索引；RabbitMQ 不可用时
 * 超时逻辑全部由定时扫描接管。故障时改配置重启，不改代码。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "feature")
public class FeatureProperties {

    private Redis redis = new Redis();

    private Mq mq = new Mq();

    @Data
    public static class Redis {

        /**
         * Redis 总开关。关闭后缓存直接未命中、限流放行、幂等退化为数据库唯一索引。
         */
        private boolean enabled = true;
    }

    @Data
    public static class Mq {

        /**
         * RabbitMQ 总开关。关闭后延迟消息与订阅消息不投递，由定时扫描兜底。
         */
        private boolean enabled = true;
    }
}
