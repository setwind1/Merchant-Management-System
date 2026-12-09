package team1.merchant.infra.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import team1.merchant.common.properties.FeatureProperties;
import team1.merchant.infra.mq.message.OrderTimeoutMessage;
import team1.merchant.infra.mq.message.ShortageTimeoutMessage;
import team1.merchant.infra.mq.message.SubscribeSendMessage;

/**
 * MQ 生产者：业务模块只调这里，不直接碰 {@link RabbitTemplate}。
 *
 * <p>投递失败一律返回 {@code false} 并记日志，<b>不抛异常</b>：订单已经有效，
 * MQ 抖动不能让用户下不了单，超时取消由定时扫描兜底（6.1、9.4）。调用方
 * 可以把返回值计入监控，但不应据此回滚业务。</p>
 *
 * <p>消息统一持久化（deliveryMode=PERSISTENT），并带 {@code messageId} 作为
 * 消费端的幂等键来源（{@code mq:dedup:{type}:{bizId}}，见 9.2）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MqProducer {

    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final FeatureProperties featureProperties;

    /**
     * 待确认订单超时（10 分钟）。
     */
    public boolean sendOrderAcceptTimeout(Long orderId) {
        OrderTimeoutMessage message = new OrderTimeoutMessage(MqConstants.TYPE_ORDER_TIMEOUT_UNACCEPTED, orderId);
        return send(MqConstants.ORDER_DELAY_EXCHANGE, MqConstants.ORDER_DELAY_10M_ROUTING_KEY,
                message, MqConstants.TYPE_ORDER_TIMEOUT_UNACCEPTED + ":" + orderId);
    }

    /**
     * 缺料确认超时（5 分钟）。
     */
    public boolean sendShortageTimeout(Long shortageId, Long orderId) {
        ShortageTimeoutMessage message = new ShortageTimeoutMessage(
                MqConstants.TYPE_SHORTAGE_TIMEOUT, shortageId, orderId);
        return send(MqConstants.ORDER_DELAY_EXCHANGE, MqConstants.ORDER_DELAY_5M_ROUTING_KEY,
                message, MqConstants.TYPE_SHORTAGE_TIMEOUT + ":" + shortageId);
    }

    /**
     * 订阅消息发送任务。
     */
    public boolean sendSubscribe(SubscribeSendMessage message) {
        if (message == null || message.accountId() == null) {
            log.warn("订阅消息任务缺少接收账号，已跳过 type={}", message == null ? null : message.templateType());
            return false;
        }
        String messageId = MqConstants.TYPE_SUBSCRIBE_SEND + ":" + message.templateType()
                + ":" + message.bizId() + ":" + message.accountId();
        return send(MqConstants.NOTIFY_EXCHANGE, MqConstants.NOTIFY_ROUTING_KEY, message, messageId);
    }

    /**
     * 通用投递。
     *
     * @return {@code true} 表示已交给 RabbitTemplate（不保证 broker 已落盘，确认回调见后续监控）
     */
    public boolean send(String exchange, String routingKey, Object payload, String messageId) {
        if (!featureProperties.getMq().isEnabled()) {
            log.warn("MQ 未启用，消息未投递 exchange={} routingKey={}", exchange, routingKey);
            return false;
        }
        RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
        if (rabbitTemplate == null) {
            log.warn("RabbitTemplate 不可用，消息未投递 exchange={} routingKey={}", exchange, routingKey);
            return false;
        }
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, payload, message -> {
                message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                message.getMessageProperties().setContentEncoding("UTF-8");
                if (StringUtils.hasText(messageId)) {
                    message.getMessageProperties().setMessageId(messageId);
                }
                return message;
            });
            return true;
        } catch (Exception e) {
            log.error("MQ 投递失败 exchange={} routingKey={} messageId={}", exchange, routingKey, messageId, e);
            return false;
        }
    }
}
