package team1.merchant.infra.mq;

/**
 * MQ 拓扑常量（见《后端总体设计文档》9.1、9.2）。
 *
 * <p>延迟投递用官方支持的 TTL + 死信队列，不使用 {@code rabbitmq_delayed_message_exchange}
 * 插件。TTL 是队列属性，所以 10 分钟与 5 分钟各建一个队列。</p>
 */
public final class MqConstants {

    private MqConstants() {
    }

    /** 订单延迟投递交换机（direct）。 */
    public static final String ORDER_DELAY_EXCHANGE = "order.delay.exchange";

    /** 待确认订单超时队列：TTL 10 分钟，到期死信到 order.dlx。 */
    public static final String ORDER_DELAY_10M_QUEUE = "order.delay.10m";
    public static final String ORDER_DELAY_10M_ROUTING_KEY = "timeout.10m";
    public static final int ORDER_DELAY_10M_TTL_MILLIS = 600_000;

    /** 缺料确认超时队列：TTL 5 分钟，到期死信到 order.dlx。 */
    public static final String ORDER_DELAY_5M_QUEUE = "order.delay.5m";
    public static final String ORDER_DELAY_5M_ROUTING_KEY = "timeout.5m";
    public static final int ORDER_DELAY_5M_TTL_MILLIS = 300_000;

    /** 订单超时死信交换机：两条延迟队列到期后统一进这里。 */
    public static final String ORDER_DLX_EXCHANGE = "order.dlx";
    public static final String ORDER_TIMEOUT_QUEUE = "order.timeout.queue";
    public static final String ORDER_TIMEOUT_ROUTING_KEY = "timeout";

    /** 订阅消息队列：只承载订阅消息发送任务（站内消息不走 MQ）。 */
    public static final String NOTIFY_EXCHANGE = "notify.exchange";
    public static final String NOTIFY_QUEUE = "notify.queue";
    public static final String NOTIFY_ROUTING_KEY = "subscribe";

    /** 消息类型（消费端据此分派，同时用于去重键）。 */
    public static final String TYPE_ORDER_TIMEOUT_UNACCEPTED = "ORDER_TIMEOUT_UNACCEPTED";
    public static final String TYPE_SHORTAGE_TIMEOUT = "SHORTAGE_TIMEOUT";
    public static final String TYPE_SUBSCRIBE_SEND = "SUBSCRIBE_SEND";
}
