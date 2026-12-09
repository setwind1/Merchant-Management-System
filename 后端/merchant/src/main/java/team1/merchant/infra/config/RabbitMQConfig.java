package team1.merchant.infra.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import team1.merchant.infra.mq.MqConstants;

/**
 * RabbitMQ 拓扑声明（见《后端总体设计文档》9.1）。
 *
 * <pre>
 * order.delay.exchange(direct)
 *   ├── order.delay.10m  (TTL 600000ms, DLX=order.dlx, key=timeout.10m)  待确认超时
 *   └── order.delay.5m   (TTL 300000ms, DLX=order.dlx, key=timeout.5m)   缺料确认超时
 * order.dlx(direct) ── order.timeout.queue (key=timeout)                 超时统一消费
 * notify.exchange(direct) ── notify.queue (key=subscribe)                订阅消息发送
 * </pre>
 *
 * <p>队列全部 {@code durable=true}、消息 {@code persistent=true}，RabbitMQ 重启不丢。
 * 用 TTL + 死信而不是延迟插件，避免多装一个社区插件（技术设计 4.7.3）。</p>
 *
 * <p>MQ 是可选依赖：{@code feature.mq.enabled=false} 时不声明任何 bean，
 * 超时逻辑由定时扫描接管（9.4、10.3）。</p>
 */
@Configuration
@EnableRabbit
@ConditionalOnProperty(name = "feature.mq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitMQConfig {

    // ===================== 订单延迟超时 =====================

    @Bean(name = MqConstants.ORDER_DELAY_EXCHANGE)
    public DirectExchange orderDelayExchange() {
        return ExchangeBuilder.directExchange(MqConstants.ORDER_DELAY_EXCHANGE).durable(true).build();
    }

    @Bean(name = MqConstants.ORDER_DELAY_10M_QUEUE)
    public Queue orderDelay10mQueue() {
        return QueueBuilder.durable(MqConstants.ORDER_DELAY_10M_QUEUE)
                .ttl(MqConstants.ORDER_DELAY_10M_TTL_MILLIS)
                .deadLetterExchange(MqConstants.ORDER_DLX_EXCHANGE)
                .deadLetterRoutingKey(MqConstants.ORDER_TIMEOUT_ROUTING_KEY)
                .build();
    }

    @Bean(name = MqConstants.ORDER_DELAY_5M_QUEUE)
    public Queue orderDelay5mQueue() {
        return QueueBuilder.durable(MqConstants.ORDER_DELAY_5M_QUEUE)
                .ttl(MqConstants.ORDER_DELAY_5M_TTL_MILLIS)
                .deadLetterExchange(MqConstants.ORDER_DLX_EXCHANGE)
                .deadLetterRoutingKey(MqConstants.ORDER_TIMEOUT_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding orderDelay10mBinding(
            @Qualifier(MqConstants.ORDER_DELAY_10M_QUEUE) Queue queue,
            @Qualifier(MqConstants.ORDER_DELAY_EXCHANGE) DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(MqConstants.ORDER_DELAY_10M_ROUTING_KEY);
    }

    @Bean
    public Binding orderDelay5mBinding(
            @Qualifier(MqConstants.ORDER_DELAY_5M_QUEUE) Queue queue,
            @Qualifier(MqConstants.ORDER_DELAY_EXCHANGE) DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(MqConstants.ORDER_DELAY_5M_ROUTING_KEY);
    }

    // ===================== 死信与超时消费 =====================

    @Bean(name = MqConstants.ORDER_DLX_EXCHANGE)
    public DirectExchange orderDlxExchange() {
        return ExchangeBuilder.directExchange(MqConstants.ORDER_DLX_EXCHANGE).durable(true).build();
    }

    @Bean(name = MqConstants.ORDER_TIMEOUT_QUEUE)
    public Queue orderTimeoutQueue() {
        return QueueBuilder.durable(MqConstants.ORDER_TIMEOUT_QUEUE).build();
    }

    @Bean
    public Binding orderTimeoutBinding(
            @Qualifier(MqConstants.ORDER_TIMEOUT_QUEUE) Queue queue,
            @Qualifier(MqConstants.ORDER_DLX_EXCHANGE) DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(MqConstants.ORDER_TIMEOUT_ROUTING_KEY);
    }

    // ===================== 订阅消息 =====================

    @Bean(name = MqConstants.NOTIFY_EXCHANGE)
    public DirectExchange notifyExchange() {
        return ExchangeBuilder.directExchange(MqConstants.NOTIFY_EXCHANGE).durable(true).build();
    }

    @Bean(name = MqConstants.NOTIFY_QUEUE)
    public Queue notifyQueue() {
        return QueueBuilder.durable(MqConstants.NOTIFY_QUEUE).build();
    }

    @Bean
    public Binding notifyBinding(
            @Qualifier(MqConstants.NOTIFY_QUEUE) Queue queue,
            @Qualifier(MqConstants.NOTIFY_EXCHANGE) DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(MqConstants.NOTIFY_ROUTING_KEY);
    }

    // ===================== 序列化 =====================

    /**
     * 与 Web 层共用 ObjectMapper，消息体按 JSON 传输；消费端 {@code __TypeId__} 头
     * 指向同一个 record 类，类型不一致时会在消费端报错而不是悄悄丢字段。
     */
    @Bean
    public MessageConverter rabbitMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
