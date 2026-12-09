package team1.merchant.order.mq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import team1.merchant.infra.cache.RedisKeys;
import team1.merchant.infra.cache.RedisService;
import team1.merchant.infra.mq.MqConstants;
import team1.merchant.order.service.OrderService;
import team1.merchant.order.service.ShortageService;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 订单超时消费者：处理延迟队列转到 {@code order.timeout.queue} 的两类消息（9.2）。
 *
 * <p>消费端先按幂等键去重，再执行条件更新；即使去重键丢失，状态机也不会重复取消。
 * 处理失败不重新入队：定时扫描会兜底（9.4），避免死信风暴。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "feature.mq", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OrderTimeoutConsumer {

    private static final Duration DEDUP_TTL = Duration.ofHours(24);

    private final ObjectMapper objectMapper;
    private final RedisService redisService;
    private final OrderService orderService;
    private final ShortageService shortageService;

    @RabbitListener(queues = MqConstants.ORDER_TIMEOUT_QUEUE)
    public void onMessage(Message message) {
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            JsonNode node = objectMapper.readTree(body);
            String type = node.path("type").asText();
            if (MqConstants.TYPE_ORDER_TIMEOUT_UNACCEPTED.equals(type)) {
                Long orderId = longValue(node, "orderId");
                if (orderId == null || !acquireDedup(type, orderId)) {
                    return;
                }
                orderService.cancelAcceptTimeout(orderId);
            } else if (MqConstants.TYPE_SHORTAGE_TIMEOUT.equals(type)) {
                Long shortageId = longValue(node, "shortageId");
                if (shortageId == null || !acquireDedup(type, shortageId)) {
                    return;
                }
                shortageService.cancelByTimeout(shortageId);
            } else {
                log.warn("未知的超时消息类型 type={}", type);
            }
        } catch (Exception e) {
            log.error("处理订单超时消息失败 body={}", body, e);
        }
    }

    private boolean acquireDedup(String type, Long bizId) {
        return redisService.setIfAbsent(RedisKeys.mqDedup(type, bizId), "1", DEDUP_TTL);
    }

    /**
     * 兼容 Long 被序列化成字符串的情况（全局 Jackson 把 Long 写成字符串）。
     */
    private Long longValue(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            return value.asLong();
        }
        String text = value.asText();
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
