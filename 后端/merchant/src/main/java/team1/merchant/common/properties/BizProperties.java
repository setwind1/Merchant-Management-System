package team1.merchant.common.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 平台规则参数（见 13.1）。
 *
 * <p>优先级：能影响单个商家体验的参数放商家档案（{@code parallel_count}、
 * {@code buffer_minutes}），属于平台规则的参数放这里，不允许商家改。</p>
 *
 * <p>注意：待确认 10 分钟、缺料确认 5 分钟是规则值（BR-08、BR-09），这里只是
 * 运维整体调整的入口，不是给商家配置的。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "biz")
public class BizProperties {

    private Order order = new Order();

    private Shortage shortage = new Shortage();

    private Queue queue = new Queue();

    @Data
    public static class Order {

        /** 待确认订单超时分钟数，默认 10（BR-08）。 */
        private int acceptTimeoutMinutes = 10;

        /** 待取餐超时小时数，默认 2（BR-15）。 */
        private int pickupTimeoutHours = 2;
    }

    @Data
    public static class Shortage {

        /** 缺料确认超时分钟数，默认 5（BR-09）。 */
        private int confirmTimeoutMinutes = 5;
    }

    @Data
    public static class Queue {

        /** 缓冲时间 B 的默认值，仅商家档案未设置时回落使用（13.1）。 */
        private int bufferMinutes = 3;
    }
}
