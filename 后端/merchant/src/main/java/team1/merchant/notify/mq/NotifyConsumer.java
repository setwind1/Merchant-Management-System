package team1.merchant.notify.mq;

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
import team1.merchant.infra.mq.message.SubscribeSendMessage;
import team1.merchant.notify.service.NotifyService;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 订阅消息消费者：{@code notify.queue} 只承载订阅消息发送任务（9.1）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "feature.mq", name = "enabled", havingValue = "true", matchIfMissing = true)
public class NotifyConsumer {

    private static final Duration DEDUP_TTL = Duration.ofHours(24);

    private final ObjectMapper objectMapper;
    private final RedisService redisService;
    private final NotifyService notifyService;

    @RabbitListener(queues = MqConstants.NOTIFY_QUEUE)
    public void onMessage(Message message) {
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            SubscribeSendMessage payload = objectMapper.readValue(body, SubscribeSendMessage.class);
            String bizKey = payload.templateType() + ":" + payload.bizId() + ":" + payload.accountId();
            if (!redisService.setIfAbsent(RedisKeys.mqDedup(MqConstants.TYPE_SUBSCRIBE_SEND, bizKey),
                    "1", DEDUP_TTL)) {
                return;
            }
            notifyService.handleSubscribeSend(payload);
        } catch (Exception e) {
            log.error("处理订阅消息任务失败 body={}", body, e);
        }
    }
}
